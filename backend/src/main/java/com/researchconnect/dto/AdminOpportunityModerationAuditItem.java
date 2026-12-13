package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityModerationAction;
import com.researchconnect.enums.OpportunityModerationStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminOpportunityModerationAuditItem(
        UUID auditEventId,
        UUID opportunityId,
        OpportunityModerationAction action,
        OpportunityModerationStatus fromStatus,
        OpportunityModerationStatus toStatus,
        UUID actorUserId,
        String actorUsername,
        String reason,
        Instant occurredAt
) {
}
