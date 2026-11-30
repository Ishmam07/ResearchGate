
package com.researchconnect.service.impl;

import com.researchconnect.dto.PasswordResetCompletionRequest;
import com.researchconnect.dto.PasswordResetCompletionResponse;
import com.researchconnect.entity.EmailOtpChallenge;
import com.researchconnect.entity.PasswordResetToken;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.OtpChallengePurpose;
import com.researchconnect.enums.OtpChallengeStatus;
import com.researchconnect.exceptions.PasswordResetFlowException;
import com.researchconnect.repository.EmailOtpChallengeRepository;
import com.researchconnect.repository.PasswordResetTokenRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.OtpCryptographyService;
import com.researchconnect.service.PasswordResetService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {

    // ==========================================
    // DEPENDENCY INJECTION
    // ==========================================

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private EmailOtpChallengeRepository challengeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OtpCryptographyService cryptographyService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private Clock clock;

    // ==========================================
    // COMPLETE PASSWORD RESET
    // ==========================================

    @Override
    @Transactional
    public PasswordResetCompletionResponse completePasswordReset(
            PasswordResetCompletionRequest request
    ) {

        if (request == null) {
            throw PasswordResetFlowException
                    .invalidOrUnavailableToken();
        }

        // ==========================================
        // 1. VALIDATE NEW PASSWORD
        // ==========================================

        validatePassword(request.newPassword());

        // ==========================================
        // 2. CALCULATE RESET TOKEN DIGEST
        // ==========================================

        final byte[] tokenDigest;

        try {

            tokenDigest =
                    cryptographyService.digestPasswordResetToken(
                            request.passwordResetToken()
                    );

        } catch (IllegalArgumentException exception) {

            throw PasswordResetFlowException
                    .invalidOrUnavailableToken();
        }

        try {

            // ==========================================
            // 3. PRE-READ THE TOKEN OWNER WITHOUT A LOCK
            // ==========================================

            // Account pseudonymization locks the user row before revoking
            // authentication tokens. Resolve the owner first without locking
            // the token, then acquire locks in the same user -> token order.
            PasswordResetToken tokenPreview =
                    passwordResetTokenRepository
                            .findByTokenDigest(tokenDigest)
                            .orElseThrow(
                                    PasswordResetFlowException::
                                            invalidOrUnavailableToken
                            );

            EmailOtpChallenge previewChallenge = tokenPreview.getChallenge();

            if (previewChallenge == null
                    || previewChallenge.getPurpose()
                    != OtpChallengePurpose.PASSWORD_RESET
                    || previewChallenge.getEmail() == null) {
                throw PasswordResetFlowException.invalidOrUnavailableToken();
            }

            User user = userRepository
                    .findByEmailAndAccountStatusForUpdate(
                            previewChallenge.getEmail(),
                            AccountStatus.ACTIVE
                    )
                    .orElseThrow(
                            PasswordResetFlowException::
                                    invalidOrUnavailableToken
                    );

            // Now lock and re-read the token after the account lock. If a
            // deletion transaction won the race, it will have revoked this
            // token and changed the challenge email before this query runs.
            PasswordResetToken resetToken =
                    passwordResetTokenRepository
                            .findByTokenDigestForUpdate(tokenDigest)
                            .orElseThrow(
                                    PasswordResetFlowException::
                                            invalidOrUnavailableToken
                            );

            Instant now = clock.instant();

            if (resetToken.getConsumedAt() != null
                    || resetToken.getRevokedAt() != null
                    || resetToken.getExpiresAt() == null
                    || !resetToken.getExpiresAt().isAfter(now)) {

                throw PasswordResetFlowException
                        .invalidOrUnavailableToken();
            }

            // ==========================================
            // 4. VERIFY RAW TOKEN AGAINST STORED DIGEST
            // ==========================================

            byte[] storedDigest = resetToken.getTokenDigest();

            try {

                if (!cryptographyService.verifyPasswordResetToken(
                        request.passwordResetToken(),
                        storedDigest
                )) {

                    throw PasswordResetFlowException
                            .invalidOrUnavailableToken();
                }

            } finally {

                Arrays.fill(storedDigest, (byte) 0);
            }

            // ==========================================
            // 5. VALIDATE ORIGINAL OTP CHALLENGE
            // ==========================================

            EmailOtpChallenge challenge =
                    resetToken.getChallenge();

            if (challenge == null
                    || challenge.getPurpose()
                    != OtpChallengePurpose.PASSWORD_RESET
                    || challenge.getStatus()
                    != OtpChallengeStatus.VERIFIED
                    || challenge.getVerifiedAt() == null
                    || challenge.getClosedAt() != null
                    || challenge.getEmail() == null) {

                throw PasswordResetFlowException
                        .invalidOrUnavailableToken();
            }

            // ==========================================
            // 6. VERIFY THE LOCKED ACCOUNT STILL MATCHES
            // ==========================================

            // The User row is already locked and active. Confirm that the
            // challenge still points to the exact same email after the token
            // row is locked; deletion may have superseded it before our lock.
            if (!user.getEmail().equals(challenge.getEmail())
                    || user.getAccountStatus() != AccountStatus.ACTIVE) {
                throw PasswordResetFlowException.invalidOrUnavailableToken();
            }

            // ==========================================
            // 7. HASH NEW PASSWORD
            // ==========================================

            String newPasswordHash =
                    passwordEncoder.encode(request.newPassword());

            // ==========================================
            // 8. UPDATE USER CREDENTIALS
            // ==========================================

            user.setPasswordHash(newPasswordHash);

            /*
             * Increment credential version.
             *
             * Existing authenticated sessions contain the old
             * credential version. Their next authenticated
             * request will be rejected by
             * CredentialVersionValidationFilter.
             *
             * Keep JPA @Version independent.
             */

            user.setCredentialVersion(
                    Math.addExact(
                            user.getCredentialVersion(),
                            1L
                    )
            );

            // ==========================================
            // 9. CONSUME PASSWORD RESET TOKEN
            // ==========================================

            resetToken.setConsumedAt(now);

            // ==========================================
            // 10. CONSUME ORIGINAL OTP CHALLENGE
            // ==========================================

            challenge.setStatus(OtpChallengeStatus.CONSUMED);
            challenge.setClosedAt(now);
            challenge.setUpdatedAt(now);

            // ==========================================
            // 11. SAVE ALL DATABASE CHANGES
            // ==========================================

            /*
             * All operations belong to the same transaction.
             *
             * If any operation fails, password update,
             * token consumption and challenge consumption
             * will all roll back.
             */

            userRepository.saveAndFlush(user);

            passwordResetTokenRepository.save(resetToken);

            challengeRepository.save(challenge);

            // ==========================================
            // 12. RETURN SUCCESS RESPONSE
            // ==========================================

            return new PasswordResetCompletionResponse(
                    "Password reset successful. Please log in again."
            );

        } finally {

            // Clear the temporary digest array.

            Arrays.fill(tokenDigest, (byte) 0);
        }
    }

    // ==========================================
    // PASSWORD VALIDATION
    // ==========================================

    private void validatePassword(String password) {

        if (password == null
                || password.codePointCount(0, password.length()) < 12) {

            throw PasswordResetFlowException.invalidPassword();
        }

        byte[] passwordBytes =
                password.getBytes(StandardCharsets.UTF_8);

        try {

            /*
             * BCrypt supports a maximum of 72 input bytes.
             *
             * Character count and UTF-8 byte count are
             * not necessarily the same.
             */

            if (passwordBytes.length > 72) {

                throw PasswordResetFlowException.invalidPassword();
            }

        } finally {

            Arrays.fill(passwordBytes, (byte) 0);
        }
    }
}
