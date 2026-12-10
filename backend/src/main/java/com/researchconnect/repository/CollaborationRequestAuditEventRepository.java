package com.researchconnect.repository;

import com.researchconnect.entity.CollaborationRequestAuditEvent;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/**
 * Append-only write surface for collaboration request audit events.
 *
 * No update or delete operations are exposed. History reading is intentionally
 * left for a later, separately authorized feature.
 */
public interface CollaborationRequestAuditEventRepository
        extends Repository<CollaborationRequestAuditEvent, UUID> {

    <S extends CollaborationRequestAuditEvent>
    S save(S event);
}
