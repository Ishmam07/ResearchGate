
package com.researchconnect.service.impl;

import com.researchconnect.configs.RateLimitPolicyProperties;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.repository.RateLimitBucketRepository;
import com.researchconnect.service.RateLimitDigestService;
import com.researchconnect.service.RateLimitService;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;

@Service
public class RateLimitServiceImpl implements RateLimitService {

    // ==========================================
    // DEPENDENCY INJECTION
    // ==========================================

    @Autowired
    private RateLimitBucketRepository rateLimitBucketRepository;

    @Autowired
    private RateLimitDigestService rateLimitDigestService;

    @Autowired
    private RateLimitPolicyProperties rateLimitPolicyProperties;

    @Autowired
    private Clock clock;

    // ==========================================
    // INITIALIZE AND VALIDATE RATE LIMIT POLICY
    // ==========================================

    @PostConstruct
    public void initializeRateLimitService() {

        validateBucketPolicy(
                "OTP_REQUEST_EMAIL",
                rateLimitPolicyProperties.getOtpRequestEmail()
        );

        validateBucketPolicy(
                "OTP_REQUEST_IP",
                rateLimitPolicyProperties.getOtpRequestIp()
        );

        validateBucketPolicy(
                "OTP_VERIFY_EMAIL",
                rateLimitPolicyProperties.getOtpVerifyEmail()
        );

        validateBucketPolicy(
                "OTP_VERIFY_IP",
                rateLimitPolicyProperties.getOtpVerifyIp()
        );

        validateBucketPolicy(
                "OTP_VERIFY_CHALLENGE",
                rateLimitPolicyProperties.getOtpVerifyChallenge()
        );

        validateBucketPolicy(
                "AFFIL_DOC_UPLOAD_USER_HOURLY",
                rateLimitPolicyProperties.getAffiliationDocumentUploadUserHourly()
        );

        validateBucketPolicy(
                "AFFIL_DOC_UPLOAD_USER_DAILY",
                rateLimitPolicyProperties.getAffiliationDocumentUploadUserDaily()
        );
    }

    // ==========================================
    // 1. CONSUME RATE-LIMIT BUCKET
    // ==========================================

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public RateLimitResult consume(
            RateLimitBucketType bucketType,
            String subject
    ) {

        if (bucketType == null) {
            throw new IllegalArgumentException(
                    "Rate-limit bucket type is required."
            );
        }

        // Get the configured policy for this bucket.
        RateLimitPolicyProperties.BucketPolicy bucketPolicy =
                getBucketPolicy(bucketType);

        int maximumRequests = bucketPolicy.getMaxRequests();

        Duration window = bucketPolicy.getWindow();

        long windowSeconds = window.getSeconds();

        // Capture the current application time.
        Instant now = clock.instant();

        /*
         * Calculate a fixed time window.
         *
         * Example:
         * 10:00:00 - 10:15:00
         * 10:15:00 - 10:30:00
         *
         * All requests during the same window
         * share the same database bucket.
         */

        long windowNumber = Math.floorDiv(
                now.getEpochSecond(),
                windowSeconds
        );

        long windowStartEpoch = Math.multiplyExact(
                windowNumber,
                windowSeconds
        );

        Instant windowStartedAt =
                Instant.ofEpochSecond(windowStartEpoch);

        Instant windowEndsAt =
                windowStartedAt.plus(window);

        // Generate an HMAC digest of the subject.
        byte[] subjectDigest =
                rateLimitDigestService.createDigest(
                        bucketType,
                        subject
                );

        try {

            /*
             * PostgreSQL atomically creates or increments
             * the bucket and returns the updated count.
             */

            int requestCount =
                    rateLimitBucketRepository.incrementAndGetCount(
                            bucketType,
                            subjectDigest,
                            windowStartedAt,
                            windowEndsAt
                    );

            boolean allowed =
                    requestCount <= maximumRequests;

            int remainingRequests = Math.max(
                    0,
                    maximumRequests - requestCount
            );

            return new RateLimitResult(
                    allowed,
                    remainingRequests,
                    windowEndsAt
            );

        } finally {

            // Clear the temporary digest array.
            Arrays.fill(subjectDigest, (byte) 0);
        }
    }

    // ==========================================
    // 2. GET BUCKET POLICY
    // ==========================================

    private RateLimitPolicyProperties.BucketPolicy getBucketPolicy(
            RateLimitBucketType bucketType
    ) {

        return switch (bucketType) {

            case OTP_REQUEST_EMAIL ->
                    rateLimitPolicyProperties.getOtpRequestEmail();

            case OTP_REQUEST_IP ->
                    rateLimitPolicyProperties.getOtpRequestIp();

            case OTP_VERIFY_EMAIL ->
                    rateLimitPolicyProperties.getOtpVerifyEmail();

            case OTP_VERIFY_IP ->
                    rateLimitPolicyProperties.getOtpVerifyIp();

            case OTP_VERIFY_CHALLENGE ->
                    rateLimitPolicyProperties.getOtpVerifyChallenge();

            case AFFIL_DOC_UPLOAD_USER_HOURLY ->
                    rateLimitPolicyProperties.getAffiliationDocumentUploadUserHourly();

            case AFFIL_DOC_UPLOAD_USER_DAILY ->
                    rateLimitPolicyProperties.getAffiliationDocumentUploadUserDaily();
        };
    }

    // ==========================================
    // 3. VALIDATE INDIVIDUAL BUCKET POLICY
    // ==========================================

    private void validateBucketPolicy(
            String bucketName,
            RateLimitPolicyProperties.BucketPolicy bucketPolicy
    ) {

        if (bucketPolicy == null) {
            throw new IllegalStateException(
                    bucketName + " rate-limit policy is missing."
            );
        }

        if (bucketPolicy.getMaxRequests() < 1) {
            throw new IllegalStateException(
                    bucketName + " maximum requests must be positive."
            );
        }

        Duration window = bucketPolicy.getWindow();

        if (window == null
                || window.isZero()
                || window.isNegative()
                || window.getSeconds() <= 0
                || window.getNano() != 0) {

            throw new IllegalStateException(
                    bucketName
                            + " rate-limit window must be a positive whole number of seconds."
            );
        }
    }
}
