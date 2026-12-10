package com.researchconnect.service;

import com.researchconnect.dto.AdminCollaborationRequestAuditHistoryResponse;
import com.researchconnect.enums.CollaborationRequestAuditRequestType;

import java.time.Instant;
import java.util.UUID;

/** Privileged, read-only access to the append-only collaboration request audit trail. */
public interface AdminCollaborationRequestAuditService {

    AdminCollaborationRequestAuditHistoryResponse searchAuditHistory(
            UUID authenticatedAdminId,
            CollaborationRequestAuditRequestType requestType,
            UUID requestId,
            UUID actorUserId,
            String actorUsername,
            Instant occurredFrom,
            Instant occurredTo,
            int page,
            int size
    );
}
