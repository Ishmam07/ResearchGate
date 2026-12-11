package com.researchconnect.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record OpportunityRoleOpeningsUpdateRequest(
        @NotNull
        @Min(1)
        @Max(100)
        Integer openingsTotal
) {
}
