package com.researchconnect.repository;

import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.enums.OpportunityStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface ResearchOpportunityRepository
        extends JpaRepository<ResearchOpportunity, UUID>, JpaSpecificationExecutor<ResearchOpportunity> {

    @Override
    @EntityGraph(attributePaths = {"creator", "moderatedBy", "researchProject"})
    Page<ResearchOpportunity> findAll(Specification<ResearchOpportunity> specification, Pageable pageable);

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


    @EntityGraph(attributePaths = {"researchProject"})
    @Query(
            value = """
                    SELECT opportunity
                    FROM ResearchOpportunity opportunity
                    LEFT JOIN opportunity.researchProject linkedProject
                    WHERE opportunity.creator.id = :creatorId
                      AND (:projectId IS NULL OR linkedProject.id = :projectId)
                      AND (:status IS NULL OR opportunity.status = :status)
                    """,
            countQuery = """
                    SELECT COUNT(opportunity.id)
                    FROM ResearchOpportunity opportunity
                    LEFT JOIN opportunity.researchProject linkedProject
                    WHERE opportunity.creator.id = :creatorId
                      AND (:projectId IS NULL OR linkedProject.id = :projectId)
                      AND (:status IS NULL OR opportunity.status = :status)
                    """
    )
    Page<ResearchOpportunity> findOwnedOpportunities(
            @Param("creatorId") UUID creatorId,
            @Param("projectId") UUID projectId,
            @Param("status") OpportunityStatus status,
            Pageable pageable
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ResearchOpportunity> findAllByResearchProject_IdAndStatusIn(
            UUID projectId,
            Collection<OpportunityStatus> statuses
    );

    boolean existsByResearchProject_IdAndStatusIn(
            UUID projectId,
            Collection<OpportunityStatus> statuses
    );

    boolean existsByResearchProject_IdAndStatusInAndIdNot(
            UUID projectId,
            Collection<OpportunityStatus> statuses,
            UUID excludedOpportunityId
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