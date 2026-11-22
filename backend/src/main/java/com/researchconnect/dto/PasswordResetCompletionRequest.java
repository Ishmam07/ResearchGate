package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetCompletionRequest(

        @NotBlank(message = "Password reset token is required.")
        @Pattern(
                regexp = "^[A-Za-z0-9_-]{43}$",
                message = "Password reset token format is invalid."
        )
        String passwordResetToken,

        @NotBlank(message = "New password is required.")
        @Size(
                min = 12,
                max = 72,
                message = "Password must contain between 12 and 72 characters."
        )
        String newPassword

) {
}