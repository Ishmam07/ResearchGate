package com.researchconnect.dto;

import com.researchconnect.enums.CollaborationRequestAuditRequestType;

import java.time.Instant;
import java.util.UUID;

/** A read-only, administrative view of one immutable request transition. */
public record AdminCollaborationRequestAuditItem(
        UUID auditEventId,
        CollaborationRequestAuditRequestType requestType,
        UUID requestId,
        String fromStatus,
        String toStatus,
        UUID actorUserId,
        String actorUsername,
        String note,
        Instant occurredAt
) {
}
