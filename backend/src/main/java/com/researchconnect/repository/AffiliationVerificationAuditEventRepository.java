package com.researchconnect.repository;

import com.researchconnect.entity.AffiliationVerificationAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/**
 * Write/read-only repository surface for append-only audit events.
 * Delete and update repository methods are deliberately not exposed.
 */
public interface AffiliationVerificationAuditEventRepository
        extends Repository<AffiliationVerificationAuditEvent, UUID> {

    <S extends AffiliationVerificationAuditEvent>
    S save(S event);

    @EntityGraph(attributePaths = "actor")
    Page<AffiliationVerificationAuditEvent>
    findAllByVerificationRecord_IdOrderByOccurredAtDescIdDesc(
            UUID verificationRecordId,
            Pageable pageable
    );
}
