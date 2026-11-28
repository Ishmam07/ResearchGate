package com.researchconnect.repository;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/**
 * Append-only repository for account lifecycle audit events.
 *
 * Update and delete operations are deliberately not exposed.
 */
public interface AccountLifecycleAuditEventRepository
        extends Repository<AccountLifecycleAuditEvent, UUID> {

    <S extends AccountLifecycleAuditEvent>
    S save(S event);

    @EntityGraph(attributePaths = {"actor", "target"})
    Page<AccountLifecycleAuditEvent>
    findAllByTarget_IdOrderByOccurredAtDescIdDesc(
            UUID targetUserId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"actor", "target"})
    Page<AccountLifecycleAuditEvent>
    findAllByActor_IdOrderByOccurredAtDescIdDesc(
            UUID actorUserId,
            Pageable pageable
    );
}