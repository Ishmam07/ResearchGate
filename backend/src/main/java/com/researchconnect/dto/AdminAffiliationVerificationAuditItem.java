package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationVerificationAuditEventType;

import java.time.Instant;
import java.util.UUID;

public record AdminAffiliationVerificationAuditItem(

        UUID auditEventId,

        UUID verificationRecordId,

        UUID documentId,

        UUID actorUserId,

        String actorUsername,

        AffiliationVerificationAuditEventType eventType,

        String reason,

        Instant occurredAt

) {
}
