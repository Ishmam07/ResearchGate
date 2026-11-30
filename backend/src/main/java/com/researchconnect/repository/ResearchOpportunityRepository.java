package com.researchconnect.repository;

import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.enums.OpportunityStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchOpportunityRepository
        extends JpaRepository<ResearchOpportunity, UUID> {

    Optional<ResearchOpportunity> findByIdAndCreator_Id(
            UUID opportunityId,
            UUID creatorId
    );

    List<ResearchOpportunity> findAllByCreator_IdOrderByUpdatedAtDesc(
            UUID creatorId
    );

    Page<ResearchOpportunity> findAllByCreator_IdAndStatusOrderByUpdatedAtDesc(
            UUID creatorId,
            OpportunityStatus status,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT opportunity
            FROM ResearchOpportunity opportunity
            WHERE opportunity.id = :opportunityId
              AND opportunity.creator.id = :creatorId
            """)
    Optional<ResearchOpportunity> findOwnedByIdForUpdate(
            @Param("opportunityId") UUID opportunityId,
            @Param("creatorId") UUID creatorId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT opportunity
            FROM ResearchOpportunity opportunity
            WHERE opportunity.id = :opportunityId
            """)
    Optional<ResearchOpportunity> findByIdForUpdate(
            @Param("opportunityId") UUID opportunityId
    );
}