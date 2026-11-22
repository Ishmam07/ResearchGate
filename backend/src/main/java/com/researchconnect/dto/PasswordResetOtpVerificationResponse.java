package com.researchconnect.dto;

import com.researchconnect.enums.OtpVerificationOutcome;

import java.time.Instant;

public record PasswordResetOtpVerificationResponse(

        OtpVerificationOutcome outcome,

        int remainingAttempts,

        String passwordResetToken,

        Instant passwordResetTokenExpiresAt

) {
}