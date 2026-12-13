package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityRequirementType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OpportunityDraftResponse(

        UUID id,

        UUID creatorAffiliationId,

        String title,

        String summary,

        String abstractText,

        String problemStatement,

        String researchArea,

        OpportunityProjectStage projectStage,

        String expectedTasks,

        String expectedDeliverables,

        BigDecimal expectedCommitmentHoursPerWeek,

        Integer durationWeeks,

        LocalDate expectedStartDate,

        Instant applicationDeadlineAt,

        String creditExpectations,

        String dataAccessRestrictions,

        OpportunityConfidentialityLevel confidentialityLevel,

        OpportunityVisibility visibility,

        OpportunityStatus status,

        Instant publishedAt,

        List<RequirementItem> requirements,

        List<RoleItem> roles,

        long version,

        Instant createdAt,

        Instant updatedAt,

        UUID researchProjectId,

        String researchProjectTitle,

        OpportunityModerationStatus moderationStatus,

        Instant moderatedAt

) {

    public record RequirementItem(

            UUID id,

            UUID opportunityRoleId,

            OpportunityRequirementType requirementType,

            String name,

            int displayOrder

    ) {
    }

    public record RoleItem(

            UUID id,

            String roleName,

            String description,

            String responsibilities,

            int openingsTotal,

            int filledOpenings,

            int displayOrder,

            List<RequirementItem> requirements

    ) {
    }
}