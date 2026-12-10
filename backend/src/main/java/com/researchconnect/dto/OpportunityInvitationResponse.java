package com.researchconnect.dto;

import com.researchconnect.dto.OpportunityDiscoveryResponse.RequirementItem;
import com.researchconnect.dto.OpportunityDiscoveryResponse.RoleItem;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OpportunityInvitationResponse(

        UUID id,

        OpportunityInvitationStatus status,

        String invitationMessage,

        Instant sentAt,

        Instant respondedAt,

        UUID inviterUserId,

        String inviterUsername,

        String inviterDisplayName,

        UUID inviteeUserId,

        String inviteeUsername,

        String inviteeDisplayName,

        UUID invitedRoleId,

        String invitedRoleName,

        OpportunityDetails opportunity

) {

    public record OpportunityDetails(

            UUID id,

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

            boolean linkedToProject,

            String creatorUsername,

            String creatorDisplayName,

            String creatorDepartmentName,

            String creatorProgramName,

            List<RequirementItem> requirements,

            List<RoleItem> roles

    ) {
    }
}
