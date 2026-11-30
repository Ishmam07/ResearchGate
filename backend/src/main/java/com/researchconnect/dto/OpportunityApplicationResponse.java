package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityApplicationStatus;

import java.time.Instant;
import java.util.UUID;

public record OpportunityApplicationResponse(

        UUID id,

        UUID opportunityId,

        String opportunityTitle,

        UUID opportunityRoleId,

        String opportunityRoleName,

        String applicantUsername,

        String applicantDisplayName,

        String applicantDepartment,

        String applicantProgram,

        String applicationStatement,

        OpportunityApplicationStatus status,

        Instant submittedAt,

        Instant updatedAt,

        Instant reviewedAt,

        String decisionNote

) {
}
