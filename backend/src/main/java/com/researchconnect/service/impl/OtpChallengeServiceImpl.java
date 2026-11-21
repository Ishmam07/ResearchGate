
package com.researchconnect.service.impl;

import com.researchconnect.configs.OtpPolicyProperties;
import com.researchconnect.entity.EmailOtpChallenge;
import com.researchconnect.entity.SignupToken;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.OtpChallengeStatus;
import com.researchconnect.enums.OtpVerificationOutcome;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.exceptions.OtpFlowException;
import com.researchconnect.repository.EmailOtpChallengeRepository;
import com.researchconnect.repository.SignupTokenRepository;
import com.researchconnect.service.AccountEmailEligibilityService;
import com.researchconnect.service.OtpChallengeService;
import com.researchconnect.service.OtpCryptographyService;
import com.researchconnect.service.OtpEmailService;
import com.researchconnect.service.RateLimitService;

import jakarta.annotation.PostConstruct;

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
         * Database operations for challenge creation,
         * verification and cleanup use an independent
         * transaction.
         */
        transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW
        );
    }

    // ==========================================
    // 1. REQUEST OTP
    // ==========================================

    @Override
    public OtpRequestResult requestOtp(
            String email,
            AccountType accountType,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        // Apply IP-based request limit first.
        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_IP,
                clientIpAddress
        );

        String normalizedEmail =
                emailEligibilityService.validateAndNormalize(
                        email,
                        accountType
                );

        // Apply email-based request limit.
        enforceRateLimit(
                RateLimitBucketType.OTP_REQUEST_EMAIL,
                normalizedEmail
        );

        PreparedOtp preparedOtp;

        try {

            preparedOtp = transactionTemplate.execute(
                    transactionStatus ->
                            createChallengeTransaction(
                                    normalizedEmail,
                                    accountType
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

        /*
         * Database transaction has committed.
         * SMTP runs outside the database transaction.
         */

        try {

            emailService.sendSignupOtp(
                    preparedOtp.email(),
                    preparedOtp.accountType(),
                    preparedOtp.otp(),
                    policy.getOtpLifetime()
            );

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

        return new OtpRequestResult(
                preparedOtp.challengeId(),
                preparedOtp.expiresAt(),
                preparedOtp.resendAvailableAt()
        );
    }

    // ==========================================
    // CREATE OTP CHALLENGE TRANSACTION
    // ==========================================

    private PreparedOtp createChallengeTransaction(
            String email,
            AccountType accountType
    ) {

        Instant now = clock.instant();

        List<EmailOtpChallenge> activeChallenges =
                challengeRepository.findActiveByEmailForUpdate(
                        email,
                        ACTIVE_STATUSES
                );

        if (activeChallenges.size() > 1) {

            throw new IllegalStateException(
                    "Multiple active OTP challenges exist for one email."
            );
        }

        if (!activeChallenges.isEmpty()) {

            EmailOtpChallenge existing =
                    activeChallenges.get(0);

            handleExistingChallenge(existing, now);
        }

        UUID challengeId = UUID.randomUUID();

        OtpCryptographyService.GeneratedOtp generatedOtp =
                cryptographyService.generateOtp(
                        challengeId,
                        email,
                        accountType.name()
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
                generatedOtp.value(),
                expiresAt,
                resendAvailableAt
        );
    }

    // ==========================================
    // 2. HANDLE EXISTING CHALLENGE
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

        if (existing.getStatus() == OtpChallengeStatus.VERIFIED) {

            Optional<SignupToken> optionalToken =
                    signupTokenRepository.findByChallenge_Id(
                            existing.getId()
                    );

            if (optionalToken.isEmpty()) {

                closeChallenge(
                        existing,
                        OtpChallengeStatus.EXPIRED,
                        now
                );

                return;
            }

            SignupToken token = optionalToken.get();

            if (token.getConsumedAt() != null) {

                closeChallenge(
                        existing,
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
                    existing,
                    OtpChallengeStatus.EXPIRED,
                    now
            );
        }
    }

    // ==========================================
    // CLOSE CHALLENGE
    // ==========================================

    private void closeChallenge(
            EmailOtpChallenge challenge,
            OtpChallengeStatus terminalStatus,
            Instant now
    ) {

        challenge.setStatus(terminalStatus);
        challenge.setClosedAt(now);
        challenge.setUpdatedAt(now);

        challengeRepository.save(challenge);
    }

    // ==========================================
    // 3. EMAIL DELIVERY FAILURE CLEANUP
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
    // 4. VERIFY OTP
    // ==========================================

    @Override
    public OtpVerificationResult verifyOtp(
            UUID challengeId,
            String suppliedOtp,
            String clientIpAddress
    ) {

        validateClientIp(clientIpAddress);

        /*
         * STEP 1:
         * Consume the IP-based rate-limit bucket.
         *
         * This happens before acquiring the challenge row lock.
         */

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_IP,
                clientIpAddress
        );

        if (challengeId == null) {

            throw OtpFlowException.challengeNotFound();
        }

        /*
         * STEP 2:
         * Read the challenge snapshot without acquiring
         * a pessimistic write lock.
         *
         * This read helps identify the email for rate limiting.
         */

        EmailOtpChallenge challengeSnapshot =
                challengeRepository.findById(challengeId)
                        .orElseThrow(
                                OtpFlowException::challengeNotFound
                        );

        /*
         * STEP 3:
         * Consume email-based and challenge-based limits.
         *
         * Each RateLimitService call commits its own
         * REQUIRES_NEW transaction before verification starts.
         */

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_EMAIL,
                challengeSnapshot.getEmail()
        );

        enforceRateLimit(
                RateLimitBucketType.OTP_VERIFY_CHALLENGE,
                challengeId.toString()
        );

        /*
         * STEP 4:
         * All rate-limit transactions have completed.
         *
         * Start the actual challenge verification transaction.
         */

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
    // VERIFY OTP INSIDE DATABASE TRANSACTION
    // ==========================================

    private OtpVerificationResult verifyOtpTransaction(
            UUID challengeId,
            String suppliedOtp
    ) {

        /*
         * This transaction begins only after all
         * independent rate-limit transactions finish.
         */

        EmailOtpChallenge challenge =
                challengeRepository.findByIdForUpdate(challengeId)
                        .orElseThrow(
                                OtpFlowException::challengeNotFound
                        );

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

        // Verify submitted OTP against the stored HMAC verifier.

        boolean validOtp = cryptographyService.verifyOtp(
                challenge.getId(),
                challenge.getEmail(),
                challenge.getAccountType().name(),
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

        // Generate a high-entropy signup token.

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
    // 5. ENFORCE RATE LIMIT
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
    // 6. VALIDATE CLIENT IP
    // ==========================================

    private void validateClientIp(String clientIpAddress) {

        if (clientIpAddress == null || clientIpAddress.isBlank()) {

            throw new IllegalArgumentException(
                    "Client IP address is required."
            );
        }
    }

    // ==========================================
    // 7. MAP EXISTING CHALLENGE STATUS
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
    // RESULT CREATION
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
    // 8. VALIDATE OTP POLICY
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

        if (policy.getMaxFailedAttempts() < 1
                || policy.getMaxFailedAttempts() > Short.MAX_VALUE) {

            throw new IllegalStateException(
                    "OTP failed-attempt limit is invalid."
            );
        }
    }

    // ==========================================
    // INTERNAL RESULT
    // ==========================================

    private record PreparedOtp(
            UUID challengeId,
            String email,
            AccountType accountType,
            String otp,
            Instant expiresAt,
            Instant resendAvailableAt
    ) {
    }
}
