
package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(

        @NotBlank(message = "Username is required.")
        @Size(
                min = 3,
                max = 30,
                message = "Username must contain between 3 and 30 characters."
        )
        @Pattern(
                regexp = "^[A-Za-z0-9._-]+$",
                message = "Username format is invalid."
        )
        String username,

        @NotBlank(message = "Password is required.")
        @Size(
                max = 72,
                message = "Password cannot exceed 72 characters."
        )
        String password

) {
}
