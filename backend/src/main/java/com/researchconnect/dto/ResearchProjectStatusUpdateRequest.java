
package com.researchconnect.dto;

import com.researchconnect.enums.ResearchProjectStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record ResearchProjectStatusUpdateRequest(

        @NotNull(message = "Target project status is required.")
        ResearchProjectStatus status,

        @NotNull(message = "Expected project version is required.")
        @PositiveOrZero
        Long expectedVersion

) {
}
