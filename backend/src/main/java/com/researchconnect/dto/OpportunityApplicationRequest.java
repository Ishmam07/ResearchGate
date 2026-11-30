package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record OpportunityApplicationRequest(

        @NotNull
        UUID affiliationId,

        @NotNull
        UUID opportunityRoleId,

        @NotBlank
        @Size(min = 30, max = 3000)
        String applicationStatement

) {
}
