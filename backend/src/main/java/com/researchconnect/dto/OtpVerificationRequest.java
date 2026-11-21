package com.researchconnect.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record OtpVerificationRequest(

        @NotNull
        UUID challengeId,

        @NotBlank
        @Pattern(
                regexp = "^[0-9]{6}$",
                message = "OTP must contain exactly 6 digits."
        )
        String otp

) {
}