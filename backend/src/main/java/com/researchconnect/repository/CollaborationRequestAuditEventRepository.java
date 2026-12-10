package com.researchconnect.repository;

import com.researchconnect.entity.CollaborationRequestAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/**
 * Append-only repository surface for collaboration request audit events.
 *
 * The only write operation is save. The separately authorized history search
 * is read-only; update and delete operations are deliberately not exposed.
 */
public interface CollaborationRequestAuditEventRepository
        extends Repository<CollaborationRequestAuditEvent, UUID>,
        JpaSpecificationExecutor<CollaborationRequestAuditEvent> {

    <S extends CollaborationRequestAuditEvent>
    S save(S event);

    @Override
    @EntityGraph(attributePaths = {
            "actor",
            "opportunityApplication",
            "opportunityInvitation",
            "researchProjectInvitation"
    })
    Page<CollaborationRequestAuditEvent> findAll(
            Specification<CollaborationRequestAuditEvent> specification,
            Pageable pageable
    );
}
