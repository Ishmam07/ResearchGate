
package com.researchconnect.dto;

import com.researchconnect.enums.ResearchProjectStage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ResearchProjectUpdateRequest(

        @NotBlank(message = "Project title is required.")
        @Size(min = 5, max = 180)
        String title,

        @Size(min = 1, max = 5000)
        String researchGoal,

        @Size(min = 2, max = 150)
        String researchArea,

        @NotNull(message = "Project stage is required.")
        ResearchProjectStage projectStage,

        LocalDate targetStartDate,

        LocalDate targetEndDate,

        @NotNull(message = "Expected project version is required.")
        @PositiveOrZero
        Long expectedVersion

) {
}
