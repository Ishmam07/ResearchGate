package com.researchconnect.repository;

import com.researchconnect.entity.OpportunityModerationAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/** Append-only surface: only insert and read operations are exposed. */
public interface OpportunityModerationAuditEventRepository
        extends Repository<OpportunityModerationAuditEvent, UUID> {

    <S extends OpportunityModerationAuditEvent> S save(S event);

    @EntityGraph(attributePaths = "actor")
    Page<OpportunityModerationAuditEvent> findAllByOpportunity_IdOrderByOccurredAtDescIdDesc(
            UUID opportunityId,
            Pageable pageable
    );
}
