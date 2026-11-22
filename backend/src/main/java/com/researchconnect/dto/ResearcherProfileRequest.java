
package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ResearcherProfileRequest(

        @NotBlank(message = "Display name is required.")
        @Size(
                max = 120,
                message = "Display name cannot exceed 120 characters."
        )
        String displayName,

        @Size(
                max = 2000,
                message = "Biography cannot exceed 2000 characters."
        )
        String biography,

        @Size(
                max = 20,
                message = "You can add at most 20 fields of interest."
        )
        List<
                @NotBlank(message = "Field of interest cannot be blank.")
                @Size(max = 120, message = "Field of interest cannot exceed 120 characters.")
                        String
                > fieldsOfInterest,

        @Size(
                max = 20,
                message = "You can add at most 20 working areas."
        )
        List<
                @NotBlank(message = "Working area cannot be blank.")
                @Size(max = 120, message = "Working area cannot exceed 120 characters.")
                        String
                > workingAreas

) {
}
