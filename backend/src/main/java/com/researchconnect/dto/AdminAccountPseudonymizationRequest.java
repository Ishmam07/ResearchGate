package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request to permanently pseudonymize a Student/Faculty account. */
public record AdminAccountPseudonymizationRequest(

        @NotBlank(message = "Confirmation is required.")
        @Size(
                max = 20,
                message = "Confirmation must not exceed 20 characters."
        )
        String confirmation,

        @NotBlank(message = "Administrative reason is required.")
        @Size(
                min = 10,
                max = 1000,
                message = "Reason must contain between 10 and 1000 characters."
        )
        String reason
) {
}
