package com.researchconnect.service;

import com.researchconnect.enums.OtpVerificationOutcome;

import java.time.Instant;
import java.util.UUID;

public interface OtpChallengeService {

    // ==========================================
    // SIGNUP OTP
    // ==========================================

    OtpRequestResult requestOtp(
            String email,
            String clientIpAddress
    );

    OtpVerificationResult verifyOtp(
            UUID challengeId,
            String suppliedOtp,
            String clientIpAddress
    );

    // ==========================================
    // PASSWORD RESET OTP
    // ==========================================

    void requestPasswordResetOtp(
            String email,
            String clientIpAddress
    );

    PasswordResetOtpVerificationResult verifyPasswordResetOtp(
            String email,
            String suppliedOtp,
            String clientIpAddress
    );

    // ==========================================
    // SIGNUP RESULT
    // ==========================================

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

    // ==========================================
    // PASSWORD RESET RESULT
    // ==========================================

    record PasswordResetOtpVerificationResult(
            OtpVerificationOutcome outcome,
            int remainingAttempts,
            String passwordResetToken,
            Instant passwordResetTokenExpiresAt
    ) {
    }
}