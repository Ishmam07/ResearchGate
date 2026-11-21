
package com.researchconnect.dto;

import com.researchconnect.enums.OtpVerificationOutcome;

import java.time.Instant;

public record OtpVerificationResponse(

        OtpVerificationOutcome outcome,

        int remainingAttempts,

        String signupToken,

        Instant signupTokenExpiresAt

) {
}
