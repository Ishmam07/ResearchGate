
package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupCompletionRequest(

        @NotBlank(message = "Signup token is required.")
        @Pattern(
                regexp = "^[A-Za-z0-9_-]{43}$",
                message = "Signup token format is invalid."
        )
        String signupToken,

        @NotBlank(message = "Username is required.")
        @Size(
                min = 3,
                max = 30,
                message = "Username must contain between 3 and 30 characters."
        )
        @Pattern(
                regexp = "^[A-Za-z0-9._-]+$",
                message = "Username can contain only letters, numbers, dots, underscores and hyphens."
        )
        String username,

        @NotBlank(message = "Password is required.")
        @Size(
                min = 12,
                max = 72,
                message = "Password must contain between 12 and 72 characters."
        )
        String password

) {
}
