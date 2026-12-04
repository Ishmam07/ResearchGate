package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;

import java.time.Instant;
import java.util.UUID;

/** Owner-only summary of a recruitment campaign linked to a Project. */
public record ResearchProjectRecruitmentOpportunityResponse(
        UUID id,
        String title,
        OpportunityStatus status,
        OpportunityVisibility visibility,
        Instant publishedAt,
        Instant applicationDeadlineAt,
        long version
) {
}
