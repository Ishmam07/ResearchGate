package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.OpportunityModerationStatus;

import java.time.Instant;
import java.util.UUID;

/** Owner-only listing item. It never appears in public discovery responses. */
public record OpportunityManagementSummaryResponse(
        UUID id,
        UUID creatorAffiliationId,
        UUID researchProjectId,
        String researchProjectTitle,
        String title,
        String summary,
        String researchArea,
        OpportunityProjectStage projectStage,
        OpportunityStatus status,
        OpportunityVisibility visibility,
        Instant publishedAt,
        Instant applicationDeadlineAt,
        long version,
        Instant createdAt,
        Instant updatedAt,
        OpportunityModerationStatus moderationStatus,
        Instant moderatedAt
) {
}
