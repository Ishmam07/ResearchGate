
package com.researchconnect.service.impl;

import com.researchconnect.configs.OtpPolicyProperties;
import com.researchconnect.entity.EmailOtpChallenge;
import com.researchconnect.entity.PasswordResetToken;
import com.researchconnect.entity.SignupToken;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.OtpChallengePurpose;
import com.researchconnect.enums.OtpChallengeStatus;
import com.researchconnect.enums.OtpVerificationOutcome;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.exceptions.OtpFlowException;
import com.researchconnect.repository.EmailOtpChallengeRepository;
import com.researchconnect.repository.PasswordResetTokenRepository;
import com.researchconnect.repository.SignupTokenRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.AccountEmailEligibilityService;
import com.researchconnect.service.OtpChallengeService;
import com.researchconnect.service.OtpCryptographyService;
import com.researchconnect.service.OtpEmailService;
import com.researchconnect.service.RateLimitService;

import jakarta.annotation.PostConstruct;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class OtpChallengeServiceImpl implements OtpChallengeService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(OtpChallengeServiceImpl.class);

    private static final List<OtpChallengeStatus> ACTIVE_STATUSES =
            List.of(
                    OtpChallengeStatus.PENDING,
                    OtpChallengeStatus.VERIFIED
            );

    // ==========================================
    // DEPENDENCY INJECTION
    // ==========================================

    @Autowired
    private EmailOtpChallengeRepository challengeRepository;

    @Autowired
    private SignupTokenRepository signupTokenRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountEmailEligibilityService emailEligibilityService;

    @Autowired
    private OtpCryptographyService cryptographyService;

    @Autowired
    private OtpEmailService emailService;

    @Autowired
    private OtpPolicyProperties policy;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private Clock clock;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    // ==========================================
    // INITIALIZATION
    // ==========================================

    @PostConstruct
    public void initializeOtpService() {

        validatePolicy();

        /*
         * Challenge creation, verification and cleanup use
         * independent database transactions.
         */

        transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    // ==========================================
    // 1. REQUEST SIGNUP OTP
    // ==========================================

    @Override
    public OtpRequestResult requestOtp(
            String email,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        // Apply IP-based request limit first.

        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_IP,
                clientIpAddress
        );

        AccountEmailEligibilityService.ValidatedAccountEmail
                validatedEmail =
                emailEligibilityService.validateAndClassify(email);

        String normalizedEmail =
                validatedEmail.normalizedEmail();

        AccountType accountType =
                validatedEmail.accountType();

        // Apply email-based request limit.

        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_EMAIL,
                normalizedEmail
        );

        PreparedOtp preparedOtp = createPreparedOtp(
                normalizedEmail,
                accountType,
                OtpChallengePurpose.SIGNUP
        );

        deliverOtp(preparedOtp);

        return new OtpRequestResult(
                preparedOtp.challengeId(),
                preparedOtp.expiresAt(),
                preparedOtp.resendAvailableAt()
        );
    }

    // ==========================================
    // 2. REQUEST PASSWORD RESET OTP
    // ==========================================

    @Override
    public void requestPasswordResetOtp(
            String email,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        /*
         * Rate limiting happens before account lookup.
         */

        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_IP,
                clientIpAddress
        );

        AccountEmailEligibilityService.ValidatedAccountEmail
                validatedEmail =
                emailEligibilityService.validateAndClassify(email);

        String normalizedEmail =
                validatedEmail.normalizedEmail();

        AccountType accountType =
                validatedEmail.accountType();

        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_EMAIL,
                normalizedEmail
        );

        /*
         * Only registered and active accounts receive
         * password-reset OTP emails.
         *
         * The public controller returns a generic response
         * regardless of whether an eligible account exists.
         */

        Optional<User> optionalUser =
                userRepository.findByEmail(normalizedEmail);

        if (optionalUser.isEmpty()
                || optionalUser.get().getAccountStatus()
                != AccountStatus.ACTIVE) {

            return;
        }

        try {

            PreparedOtp preparedOtp = createPreparedOtp(
                    normalizedEmail,
                    accountType,
                    OtpChallengePurpose.PASSWORD_RESET
            );

            deliverOtp(preparedOtp);

        } catch (RuntimeException exception) {

            /*
             * Do not reveal account-specific challenge state
             * or email-delivery failures in the public response.
             *
             * Do not log the submitted email or OTP.
             */

            LOGGER.warn(
                    "Password-reset OTP request was not completed. "
                            + "Failure type: {}",
                    exception.getClass().getSimpleName()
            );
        }
    }

    // ==========================================
    // 3. PREPARE A NEW OTP CHALLENGE
    // ==========================================

    private PreparedOtp createPreparedOtp(
            String email,
            AccountType accountType,
            OtpChallengePurpose purpose
    ) {

        final PreparedOtp preparedOtp;

        try {

            preparedOtp = transactionTemplate.execute(
                    transactionStatus ->
                            createChallengeTransaction(
                                    email,
                                    accountType,
                                    purpose
                            )
            );

        } catch (DataIntegrityViolationException exception) {

            throw OtpFlowException.requestConflict(exception);
        }

        if (preparedOtp == null) {

            throw new IllegalStateException(
                    "OTP challenge creation returned no result."
            );
        }

        return preparedOtp;
    }

    // ==========================================
    // 4. CREATE OTP CHALLENGE TRANSACTION
    // ==========================================

    private PreparedOtp createChallengeTransaction(
            String email,
            AccountType accountType,
            OtpChallengePurpose purpose
    ) {

        Instant now = clock.instant();

        /*
         * Password-reset challenge creation must use the same lock order
         * as account pseudonymization: User row first, then OTP challenge.
         * This prevents a reset challenge from being created for the former
         * email after the account deletion transaction has scrubbed it.
         */
        if (purpose == OtpChallengePurpose.PASSWORD_RESET) {
            userRepository.findByEmailAndAccountStatusForUpdate(
                    email,
                    AccountStatus.ACTIVE
            ).orElseThrow(OtpFlowException::emailNotEligible);
        }

        /*
         * Only inspect active challenges belonging to
         * the same email AND purpose.
         *
         * SIGNUP and PASSWORD_RESET remain independent.
         */

        List<EmailOtpChallenge> activeChallenges =
                challengeRepository.findActiveByEmailAndPurposeForUpdate(
                        email,
                        purpose,
                        ACTIVE_STATUSES
                );

        if (activeChallenges.size() > 1) {

            throw new IllegalStateException(
                    "Multiple active OTP challenges exist "
                            + "for one email and purpose."
            );
        }

        if (!activeChallenges.isEmpty()) {

            handleExistingChallenge(
                    activeChallenges.get(0),
                    now
            );
        }

        UUID challengeId = UUID.randomUUID();

        OtpCryptographyService.GeneratedOtp generatedOtp =
                cryptographyService.generateOtp(
                        challengeId,
                        email,
                        accountType.name(),
                        purpose
                );

        Instant expiresAt = now.plus(
                policy.getOtpLifetime()
        );

        Instant resendAvailableAt = now.plus(
                policy.getResendCooldown()
        );

        EmailOtpChallenge challenge = new EmailOtpChallenge();

        challenge.setId(challengeId);
        challenge.setEmail(email);
        challenge.setAccountType(accountType);
        challenge.setPurpose(purpose);
        challenge.setOtpVerifier(generatedOtp.verifier());
        challenge.setStatus(OtpChallengeStatus.PENDING);
        challenge.setFailedAttempts((short) 0);
        challenge.setExpiresAt(expiresAt);
        challenge.setResendAvailableAt(resendAvailableAt);
        challenge.setCreatedAt(now);
        challenge.setUpdatedAt(now);

        challengeRepository.saveAndFlush(challenge);

        return new PreparedOtp(
                challengeId,
                email,
                accountType,
                purpose,
                generatedOtp.value(),
                expiresAt,
                resendAvailableAt
        );
    }

    // ==========================================
    // 5. HANDLE EXISTING CHALLENGE
    // ==========================================

    private void handleExistingChallenge(
            EmailOtpChallenge existing,
            Instant now
    ) {

        if (existing.getStatus() == OtpChallengeStatus.PENDING) {

            if (!existing.getExpiresAt().isAfter(now)) {

                closeChallenge(
                        existing,
                        OtpChallengeStatus.EXPIRED,
                        now
                );

                return;
            }

            if (now.isBefore(existing.getResendAvailableAt())) {

                throw OtpFlowException.resendCooldown(
                        existing.getResendAvailableAt()
                );
            }

            closeChallenge(
                    existing,
                    OtpChallengeStatus.SUPERSEDED,
                    now
            );

            return;
        }

        if (existing.getStatus() != OtpChallengeStatus.VERIFIED) {
            return;
        }

        /*
         * Each purpose has its own authorization token type.
         */

        if (existing.getPurpose() == OtpChallengePurpose.SIGNUP) {

            handleExistingSignupToken(existing, now);

            return;
        }

        if (existing.getPurpose()
                == OtpChallengePurpose.PASSWORD_RESET) {

            handleExistingPasswordResetToken(existing, now);
        }
    }

    // ==========================================
    // 6. HANDLE EXISTING SIGNUP TOKEN
    // ==========================================

    private void handleExistingSignupToken(
            EmailOtpChallenge challenge,
            Instant now
    ) {

        Optional<SignupToken> optionalToken =
                signupTokenRepository.findByChallenge_Id(
                        challenge.getId()
                );

        if (optionalToken.isEmpty()) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.EXPIRED,
                    now
            );

            return;
        }

        SignupToken token = optionalToken.get();

        if (token.getConsumedAt() != null) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.CONSUMED,
                    now
            );

            return;
        }

        boolean tokenStillUsable =
                token.getRevokedAt() == null
                        && token.getExpiresAt().isAfter(now);

        if (tokenStillUsable) {

            throw OtpFlowException.alreadyVerified();
        }

        if (token.getRevokedAt() == null) {

            token.setRevokedAt(now);

            signupTokenRepository.save(token);
        }

        closeChallenge(
                challenge,
                OtpChallengeStatus.EXPIRED,
                now
        );
    }

    // ==========================================
    // 7. HANDLE EXISTING PASSWORD RESET TOKEN
    // ==========================================

    private void handleExistingPasswordResetToken(
            EmailOtpChallenge challenge,
            Instant now
    ) {

        Optional<PasswordResetToken> optionalToken =
                passwordResetTokenRepository.findByChallenge_Id(
                        challenge.getId()
                );

        if (optionalToken.isEmpty()) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.EXPIRED,
                    now
            );

            return;
        }

        PasswordResetToken token = optionalToken.get();

        if (token.getConsumedAt() != null) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.CONSUMED,
                    now
            );

            return;
        }

        boolean tokenStillUsable =
                token.getRevokedAt() == null
                        && token.getExpiresAt().isAfter(now);

        if (tokenStillUsable) {

            throw OtpFlowException.alreadyVerified();
        }

        if (token.getRevokedAt() == null) {

            token.setRevokedAt(now);

            passwordResetTokenRepository.save(token);
        }

        closeChallenge(
                challenge,
                OtpChallengeStatus.EXPIRED,
                now
        );
    }

    // ==========================================
    // 8. CLOSE CHALLENGE
    // ==========================================

    private void closeChallenge(
            EmailOtpChallenge challenge,
            OtpChallengeStatus terminalStatus,
            Instant now
    ) {

        challenge.setStatus(terminalStatus);
        challenge.setClosedAt(now);
        challenge.setUpdatedAt(now);

        /*
         * Flush terminal status before inserting a replacement.
         *
         * V9 permits at most one active challenge per
         * (email, purpose) pair.
         */

        challengeRepository.saveAndFlush(challenge);
    }

    // ==========================================
    // 9. OTP EMAIL DELIVERY
    // ==========================================

    private void deliverOtp(PreparedOtp preparedOtp) {

        try {

            if (preparedOtp.purpose()
                    == OtpChallengePurpose.SIGNUP) {

                /*
                 * Lock and re-check the challenge before sending. Account
                 * pseudonymization supersedes old challenges under the same
                 * row lock, so an in-flight signup request cannot send a stale
                 * OTP after its challenge email has been pseudonymized.
                 */
                transactionTemplate.executeWithoutResult(transactionStatus -> {
                    EmailOtpChallenge lockedChallenge =
                            challengeRepository.findByIdForUpdate(
                                    preparedOtp.challengeId()
                            ).orElseThrow(OtpFlowException::challengeNotFound);

                    if (!preparedOtp.email().equals(lockedChallenge.getEmail())
                            || lockedChallenge.getPurpose() != OtpChallengePurpose.SIGNUP
                            || lockedChallenge.getStatus() != OtpChallengeStatus.PENDING
                            || !lockedChallenge.getExpiresAt().isAfter(clock.instant())) {
                        throw OtpFlowException.challengeNotFound();
                    }

                    emailService.sendSignupOtp(
                            preparedOtp.email(),
                            preparedOtp.accountType(),
                            preparedOtp.otp(),
                            policy.getOtpLifetime()
                    );
                });

            } else if (preparedOtp.purpose()
                    == OtpChallengePurpose.PASSWORD_RESET) {

                /*
                 * Hold the active User row lock until SMTP delivery completes.
                 * Pseudonymization acquires the same User row first, then OTP
                 * challenge rows. Therefore either the OTP email is sent before
                 * deletion proceeds, or deletion wins and the email is not sent.
                 * This avoids an in-flight password-reset request sending to a
                 * former address after account deletion has committed.
                 *
                 * Trade-off: the database row lock is held during bounded SMTP
                 * delivery. The mail client must retain its configured timeouts.
                 */
                transactionTemplate.executeWithoutResult(transactionStatus -> {
                    userRepository.findByEmailAndAccountStatusForUpdate(
                            preparedOtp.email(),
                            AccountStatus.ACTIVE
                    ).orElseThrow(OtpFlowException::emailNotEligible);

                    EmailOtpChallenge lockedChallenge =
                            challengeRepository.findByIdForUpdate(
                                    preparedOtp.challengeId()
                            ).orElseThrow(OtpFlowException::challengeNotFound);

                    if (!preparedOtp.email().equals(lockedChallenge.getEmail())
                            || lockedChallenge.getPurpose()
                            != OtpChallengePurpose.PASSWORD_RESET
                            || lockedChallenge.getStatus()
                            != OtpChallengeStatus.PENDING
                            || !lockedChallenge.getExpiresAt().isAfter(clock.instant())) {
                        throw OtpFlowException.challengeNotFound();
                    }

                    emailService.sendPasswordResetOtp(
                            preparedOtp.email(),
                            preparedOtp.accountType(),
                            preparedOtp.otp(),
                            policy.getOtpLifetime()
                    );
                });

            } else {

                throw new IllegalStateException(
                        "Unsupported OTP challenge purpose."
                );
            }

        } catch (RuntimeException deliveryFailure) {

            try {

                expirePendingChallenge(
                        preparedOtp.challengeId()
                );

            } catch (RuntimeException cleanupFailure) {

                deliveryFailure.addSuppressed(cleanupFailure);
            }

            if (deliveryFailure instanceof OtpFlowException otpException) {
                throw otpException;
            }

            throw OtpFlowException.emailDeliveryFailed(
                    deliveryFailure
            );
        }
    }

    // ==========================================
    // 10. EMAIL DELIVERY FAILURE CLEANUP
    // ==========================================

    private void expirePendingChallenge(UUID challengeId) {

        transactionTemplate.executeWithoutResult(status ->

                challengeRepository.findByIdForUpdate(challengeId)
                        .ifPresent(challenge -> {

                            if (challenge.getStatus()
                                    == OtpChallengeStatus.PENDING) {

                                closeChallenge(
                                        challenge,
                                        OtpChallengeStatus.EXPIRED,
                                        clock.instant()
                                );
                            }
                        })
        );
    }

    // ==========================================
    // 11. VERIFY SIGNUP OTP
    // ==========================================

    @Override
    public OtpVerificationResult verifyOtp(
            UUID challengeId,
            String suppliedOtp,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_IP,
                clientIpAddress
        );

        if (challengeId == null) {

            throw OtpFlowException.challengeNotFound();
        }

        EmailOtpChallenge challengeSnapshot =
                challengeRepository.findById(challengeId)
                        .orElseThrow(
                                OtpFlowException::challengeNotFound
                        );

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_EMAIL,
                challengeSnapshot.getEmail()
        );

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_CHALLENGE,
                challengeId.toString()
        );

        OtpVerificationResult result =
                transactionTemplate.execute(
                        transactionStatus ->
                                verifyOtpTransaction(
                                        challengeId,
                                        suppliedOtp
                                )
                );

        if (result == null) {

            throw new IllegalStateException(
                    "OTP verification returned no result."
            );
        }

        return result;
    }

    // ==========================================
    // 12. VERIFY SIGNUP OTP TRANSACTION
    // ==========================================

    private OtpVerificationResult verifyOtpTransaction(
            UUID challengeId,
            String suppliedOtp
    ) {

        EmailOtpChallenge challenge =
                challengeRepository.findByIdForUpdate(challengeId)
                        .orElseThrow(
                                OtpFlowException::challengeNotFound
                        );

        /*
         * A password-reset challenge must never issue
         * a signup authorization token.
         */

        if (challenge.getPurpose() != OtpChallengePurpose.SIGNUP) {

            throw OtpFlowException.challengeNotFound();
        }

        Instant now = clock.instant();

        if (challenge.getStatus() != OtpChallengeStatus.PENDING) {

            return resultForExistingStatus(challenge);
        }

        // Check OTP expiry.

        if (!challenge.getExpiresAt().isAfter(now)) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.EXPIRED,
                    now
            );

            return createResult(
                    OtpVerificationOutcome.EXPIRED,
                    0,
                    null,
                    null
            );
        }

        // Verify OTP against the stored HMAC verifier.

        boolean validOtp = cryptographyService.verifyOtp(
                challenge.getId(),
                challenge.getEmail(),
                challenge.getAccountType().name(),
                OtpChallengePurpose.SIGNUP,
                suppliedOtp,
                challenge.getOtpVerifier()
        );

        // Handle incorrect OTP.

        if (!validOtp) {

            int failedAttempts =
                    challenge.getFailedAttempts() + 1;

            challenge.setFailedAttempts(
                    (short) failedAttempts
            );

            if (failedAttempts >= policy.getMaxFailedAttempts()) {

                closeChallenge(
                        challenge,
                        OtpChallengeStatus.LOCKED,
                        now
                );

                return createResult(
                        OtpVerificationOutcome.LOCKED,
                        0,
                        null,
                        null
                );
            }

            challengeRepository.save(challenge);

            int remainingAttempts =
                    policy.getMaxFailedAttempts() - failedAttempts;

            return createResult(
                    OtpVerificationOutcome.INVALID,
                    remainingAttempts,
                    null,
                    null
            );
        }

        // Prevent duplicate signup token issuance.

        if (signupTokenRepository
                .findByChallenge_Id(challenge.getId())
                .isPresent()) {

            throw new IllegalStateException(
                    "A signup token already exists for this challenge."
            );
        }

        // Generate signup authorization token.

        OtpCryptographyService.GeneratedSignupToken generatedToken =
                cryptographyService.generateSignupToken();

        Instant tokenExpiresAt = now.plus(
                policy.getSignupTokenLifetime()
        );

        SignupToken signupToken = new SignupToken();

        signupToken.setChallenge(challenge);
        signupToken.setTokenDigest(generatedToken.digest());
        signupToken.setIssuedAt(now);
        signupToken.setExpiresAt(tokenExpiresAt);

        // Update challenge state.

        challenge.setStatus(OtpChallengeStatus.VERIFIED);
        challenge.setVerifiedAt(now);
        challenge.setUpdatedAt(now);

        challengeRepository.save(challenge);
        signupTokenRepository.saveAndFlush(signupToken);

        /*
         * Both operations commit atomically.
         * Raw token is returned only after transaction commit.
         */

        return createResult(
                OtpVerificationOutcome.VERIFIED,
                0,
                generatedToken.rawToken(),
                tokenExpiresAt
        );
    }

    // ==========================================
    // 13. VERIFY PASSWORD RESET OTP
    // ==========================================

    @Override
    public PasswordResetOtpVerificationResult verifyPasswordResetOtp(
            String email,
            String suppliedOtp,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        // Apply IP-based verification rate limit.

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_IP,
                clientIpAddress
        );

        // Validate and normalize institutional email.

        AccountEmailEligibilityService.ValidatedAccountEmail
                validatedEmail =
                emailEligibilityService.validateAndClassify(email);

        String normalizedEmail =
                validatedEmail.normalizedEmail();

        // Apply email-based verification rate limit.

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_EMAIL,
                normalizedEmail
        );

        /*
         * Find only active password-reset challenges.
         *
         * Signup challenges must never be selected here.
         */

        Optional<EmailOtpChallenge> optionalChallenge =
                challengeRepository
                        .findFirstByEmailAndPurposeAndStatusInOrderByCreatedAtDesc(
                                normalizedEmail,
                                OtpChallengePurpose.PASSWORD_RESET,
                                ACTIVE_STATUSES
                        );

        if (optionalChallenge.isEmpty()) {

            return createPasswordResetResult(
                    OtpVerificationOutcome.INVALID,
                    0,
                    null,
                    null
            );
        }

        EmailOtpChallenge challengeSnapshot =
                optionalChallenge.get();

        // Apply challenge-specific verification limit.

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_CHALLENGE,
                challengeSnapshot.getId().toString()
        );

        PasswordResetOtpVerificationResult result =
                transactionTemplate.execute(
                        transactionStatus ->
                                verifyPasswordResetOtpTransaction(
                                        challengeSnapshot.getId(),
                                        suppliedOtp
                                )
                );

        if (result == null) {

            throw new IllegalStateException(
                    "Password-reset OTP verification returned no result."
            );
        }

        return result;
    }

    // ==========================================
    // 14. VERIFY PASSWORD RESET OTP TRANSACTION
    // ==========================================

    private PasswordResetOtpVerificationResult
    verifyPasswordResetOtpTransaction(
            UUID challengeId,
            String suppliedOtp
    ) {

        EmailOtpChallenge challenge =
                challengeRepository.findByIdForUpdate(challengeId)
                        .orElseThrow(
                                OtpFlowException::challengeNotFound
                        );

        /*
         * Defensive purpose check.
         * Only PASSWORD_RESET challenges may issue reset tokens.
         */

        if (challenge.getPurpose()
                != OtpChallengePurpose.PASSWORD_RESET) {

            return createPasswordResetResult(
                    OtpVerificationOutcome.INVALID,
                    0,
                    null,
                    null
            );
        }

        Instant now = clock.instant();

        /*
         * Every non-pending public result is mapped to
         * the same generic INVALID response.
         */

        if (challenge.getStatus() != OtpChallengeStatus.PENDING) {

            return passwordResetResultForExistingStatus(challenge);
        }

        // Check OTP expiry.

        if (!challenge.getExpiresAt().isAfter(now)) {

            closeChallenge(
                    challenge,
                    OtpChallengeStatus.EXPIRED,
                    now
            );

            return createPasswordResetResult(
                    OtpVerificationOutcome.INVALID,
                    0,
                    null,
                    null
            );
        }

        // Verify submitted OTP.

        boolean validOtp = cryptographyService.verifyOtp(
                challenge.getId(),
                challenge.getEmail(),
                challenge.getAccountType().name(),
                OtpChallengePurpose.PASSWORD_RESET,
                suppliedOtp,
                challenge.getOtpVerifier()
        );

        // Handle incorrect OTP.

        if (!validOtp) {

            int failedAttempts =
                    challenge.getFailedAttempts() + 1;

            challenge.setFailedAttempts(
                    (short) failedAttempts
            );

            if (failedAttempts >= policy.getMaxFailedAttempts()) {

                closeChallenge(
                        challenge,
                        OtpChallengeStatus.LOCKED,
                        now
                );

            } else {

                challengeRepository.save(challenge);
            }

            /*
             * Do not reveal remaining attempts or the challenge
             * state through the password-reset endpoint.
             */

            return createPasswordResetResult(
                    OtpVerificationOutcome.INVALID,
                    0,
                    null,
                    null
            );
        }

        // Prevent duplicate password-reset token issuance.

        if (passwordResetTokenRepository
                .findByChallenge_Id(challenge.getId())
                .isPresent()) {

            return createPasswordResetResult(
                    OtpVerificationOutcome.INVALID,
                    0,
                    null,
                    null
            );
        }

        // Generate separate password-reset authorization token.

        OtpCryptographyService.GeneratedPasswordResetToken generatedToken =
                cryptographyService.generatePasswordResetToken();

        Instant tokenExpiresAt = now.plus(
                policy.getPasswordResetTokenLifetime()
        );

        PasswordResetToken resetToken = new PasswordResetToken();

        resetToken.setChallenge(challenge);
        resetToken.setTokenDigest(generatedToken.digest());
        resetToken.setIssuedAt(now);
        resetToken.setExpiresAt(tokenExpiresAt);

        // Update challenge state.

        challenge.setStatus(OtpChallengeStatus.VERIFIED);
        challenge.setVerifiedAt(now);
        challenge.setUpdatedAt(now);

        challengeRepository.save(challenge);
        passwordResetTokenRepository.saveAndFlush(resetToken);

        /*
         * The raw token is returned only after the transaction
         * commits. The database stores only its digest.
         */

        return createPasswordResetResult(
                OtpVerificationOutcome.VERIFIED,
                0,
                generatedToken.rawToken(),
                tokenExpiresAt
        );
    }

    // ==========================================
    // 15. ENFORCE RATE LIMIT
    // ==========================================

    private void enforceRateLimit(
            RateLimitBucketType bucketType,
            String subject
    ) {

        RateLimitService.RateLimitResult result =
                rateLimitService.consume(
                        bucketType,
                        subject
                );

        if (!result.allowed()) {

            throw OtpFlowException.rateLimitExceeded(
                    result.windowEndsAt()
            );
        }
    }

    // ==========================================
    // 16. VALIDATE CLIENT IP
    // ==========================================

    private void validateClientIp(String clientIpAddress) {

        if (clientIpAddress == null || clientIpAddress.isBlank()) {

            throw new IllegalArgumentException(
                    "Client IP address is required."
            );
        }
    }

    // ==========================================
    // 17. MAP EXISTING SIGNUP CHALLENGE STATUS
    // ==========================================

    private OtpVerificationResult resultForExistingStatus(
            EmailOtpChallenge challenge
    ) {

        OtpVerificationOutcome outcome =
                switch (challenge.getStatus()) {

                    case VERIFIED ->
                            OtpVerificationOutcome.ALREADY_VERIFIED;

                    case EXPIRED ->
                            OtpVerificationOutcome.EXPIRED;

                    case LOCKED ->
                            OtpVerificationOutcome.LOCKED;

                    default ->
                            OtpVerificationOutcome.NOT_PENDING;
                };

        return createResult(
                outcome,
                0,
                null,
                null
        );
    }

    // ==========================================
    // 18. MAP EXISTING PASSWORD RESET CHALLENGE STATUS
    // ==========================================

    private PasswordResetOtpVerificationResult
    passwordResetResultForExistingStatus(
            EmailOtpChallenge challenge
    ) {

        /*
         * Do not expose whether the challenge is:
         *
         * - Already verified
         * - Expired
         * - Locked
         * - Superseded
         * - Consumed
         *
         * All failure states use the same public response.
         */

        return createPasswordResetResult(
                OtpVerificationOutcome.INVALID,
                0,
                null,
                null
        );
    }

    // ==========================================
    // 19. CREATE SIGNUP VERIFICATION RESULT
    // ==========================================

    private OtpVerificationResult createResult(
            OtpVerificationOutcome outcome,
            int remainingAttempts,
            String signupToken,
            Instant tokenExpiresAt
    ) {

        return new OtpVerificationResult(
                outcome,
                remainingAttempts,
                signupToken,
                tokenExpiresAt
        );
    }

    // ==========================================
    // 20. CREATE PASSWORD RESET VERIFICATION RESULT
    // ==========================================

    private PasswordResetOtpVerificationResult
    createPasswordResetResult(
            OtpVerificationOutcome outcome,
            int remainingAttempts,
            String passwordResetToken,
            Instant tokenExpiresAt
    ) {

        return new PasswordResetOtpVerificationResult(
                outcome,
                remainingAttempts,
                passwordResetToken,
                tokenExpiresAt
        );
    }

    // ==========================================
    // 21. VALIDATE OTP POLICY
    // ==========================================

    private void validatePolicy() {

        if (policy.getOtpLifetime() == null
                || policy.getOtpLifetime().isZero()
                || policy.getOtpLifetime().isNegative()) {

            throw new IllegalStateException(
                    "OTP lifetime must be positive."
            );
        }

        if (policy.getResendCooldown() == null
                || policy.getResendCooldown().isNegative()) {

            throw new IllegalStateException(
                    "OTP resend cooldown cannot be negative."
            );
        }

        if (policy.getSignupTokenLifetime() == null
                || policy.getSignupTokenLifetime().isZero()
                || policy.getSignupTokenLifetime().isNegative()) {

            throw new IllegalStateException(
                    "Signup token lifetime must be positive."
            );
        }

        if (policy.getPasswordResetTokenLifetime() == null
                || policy.getPasswordResetTokenLifetime().isZero()
                || policy.getPasswordResetTokenLifetime().isNegative()) {

            throw new IllegalStateException(
                    "Password-reset token lifetime must be positive."
            );
        }

        if (policy.getMaxFailedAttempts() < 1
                || policy.getMaxFailedAttempts() > Short.MAX_VALUE) {

            throw new IllegalStateException(
                    "OTP failed-attempt limit is invalid."
            );
        }
    }

    // ==========================================
    // 22. INTERNAL PREPARED OTP
    // ==========================================

    private record PreparedOtp(
            UUID challengeId,
            String email,
            AccountType accountType,
            OtpChallengePurpose purpose,
            String otp,
            Instant expiresAt,
            Instant resendAvailableAt
    ) {
    }
}
