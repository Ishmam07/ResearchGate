package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record OpportunityStatusUpdateRequest(
        @NotNull OpportunityStatus status,
        @NotNull @PositiveOrZero Long expectedVersion
) {
}
