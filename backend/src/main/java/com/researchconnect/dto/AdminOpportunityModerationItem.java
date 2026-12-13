package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;

import java.time.Instant;
import java.util.UUID;

public record AdminOpportunityModerationItem(
        UUID opportunityId,
        String title,
        String summary,
        String researchArea,
        UUID ownerUserId,
        String ownerUsername,
        OpportunityStatus opportunityStatus,
        OpportunityVisibility visibility,
        OpportunityConfidentialityLevel confidentialityLevel,
        OpportunityModerationStatus moderationStatus,
        Instant publishedAt,
        Instant createdAt,
        Instant updatedAt,
        Instant moderatedAt,
        UUID moderatedByUserId,
        String moderatedByUsername,
        long version
) {
}
