
package com.researchconnect.service;

import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.OtpVerificationOutcome;

import java.time.Instant;
import java.util.UUID;

public interface OtpChallengeService {

    OtpRequestResult requestOtp(
            String email,
            AccountType accountType,
            String clientIpAddress
    );

    OtpVerificationResult verifyOtp(
            UUID challengeId,
            String suppliedOtp,
            String clientIpAddress
    );

    record OtpRequestResult(
            UUID challengeId,
            Instant expiresAt,
            Instant resendAvailableAt
    ) {
    }

    record OtpVerificationResult(
            OtpVerificationOutcome outcome,
            int remainingAttempts,
            String signupToken,
            Instant signupTokenExpiresAt
    ) {
    }
}
