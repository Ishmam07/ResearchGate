
package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ResearchProjectResponse(

        UUID id,

        UUID ownerUserId,

        UUID ownerAffiliationId,

        AffiliationType ownerAffiliationType,

        String institutionCode,

        String institutionName,

        String departmentName,

        String programName,

        UUID sourceOpportunityId,

        String sourceOpportunityTitle,

        String title,

        String researchGoal,

        String researchArea,

        ResearchProjectStage projectStage,

        ResearchProjectStatus status,

        LocalDate targetStartDate,

        LocalDate targetEndDate,

        Instant activatedAt,

        Instant completedAt,

        Instant cancelledAt,

        Instant archivedAt,

        List<ProjectMilestoneResponse> milestones,

        List<ResearchProjectRecruitmentOpportunityResponse> recruitmentOpportunities,

        long version,

        Instant createdAt,

        Instant updatedAt

) {
}
