
package com.researchconnect.dto;

import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ResearchProjectSummaryResponse(

        UUID id,

        String title,

        String researchArea,

        ResearchProjectStage projectStage,

        ResearchProjectStatus status,

        LocalDate targetStartDate,

        LocalDate targetEndDate,

        UUID sourceOpportunityId,

        String sourceOpportunityTitle,

        long version,

        Instant createdAt,

        Instant updatedAt,

        ResearchProjectMembershipStatus membershipStatus

) {
}
