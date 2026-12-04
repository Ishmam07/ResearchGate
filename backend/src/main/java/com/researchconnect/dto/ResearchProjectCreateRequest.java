
package com.researchconnect.dto;

import com.researchconnect.enums.ResearchProjectStage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ResearchProjectCreateRequest(

        @NotNull(message = "Project affiliation is required.")
        UUID affiliationId,

        // Optional: when created from an existing opportunity.
        UUID sourceOpportunityId,

        @NotBlank(message = "Project title is required.")
        @Size(
                min = 5,
                max = 180,
                message = "Project title must contain between 5 and 180 characters."
        )
        String title,

        @Size(
                min = 1,
                max = 5000,
                message = "Research goal cannot exceed 5000 characters."
        )
        String researchGoal,

        @Size(
                min = 2,
                max = 150,
                message = "Research area must contain between 2 and 150 characters."
        )
        String researchArea,

        // Defaults to IDEA when omitted.
        ResearchProjectStage projectStage,

        LocalDate targetStartDate,

        LocalDate targetEndDate

) {
}
