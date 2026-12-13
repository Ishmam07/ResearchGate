package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityModerationAction;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminOpportunityModerationRequest(
        @NotNull OpportunityModerationAction action,
        @NotBlank @Size(min = 10, max = 1000) String reason
) {
}
