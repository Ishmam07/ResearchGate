package com.researchconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ResearcherProfileAvailabilityRequest(

        @NotBlank(message = "Availability timezone is required.")
        @Size(
                max = 64,
                message = "Timezone cannot exceed 64 characters."
        )
        String availabilityTimezone,

        @NotNull(message = "Availability slots are required.")
        @Size(
                max = 50,
                message = "You can add at most 50 availability slots."
        )
        List<
                @NotNull
                @Valid
                        ResearcherProfileAvailabilitySlotRequest
                > slots

) {
}