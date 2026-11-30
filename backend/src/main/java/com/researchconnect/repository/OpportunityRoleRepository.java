package com.researchconnect.repository;

import com.researchconnect.entity.OpportunityRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OpportunityRoleRepository
        extends JpaRepository<OpportunityRole, UUID> {

    List<OpportunityRole> findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(
            UUID opportunityId
    );

    Optional<OpportunityRole> findByIdAndOpportunity_Id(
            UUID roleId,
            UUID opportunityId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT opportunityRole
            FROM OpportunityRole opportunityRole
            WHERE opportunityRole.id = :roleId
              AND opportunityRole.opportunity.id = :opportunityId
            """)
    Optional<OpportunityRole> findOwnedByIdForUpdate(
            @Param("roleId") UUID roleId,
            @Param("opportunityId") UUID opportunityId
    );

    // Bulk-load roles for an opportunity discovery page.

    @Query("""
            SELECT opportunityRole
            FROM OpportunityRole opportunityRole
            WHERE opportunityRole.opportunity.id IN :opportunityIds
            ORDER BY opportunityRole.opportunity.id ASC,
                     opportunityRole.displayOrder ASC,
                     opportunityRole.id ASC
            """)
    List<OpportunityRole> findAllForOpportunities(
            @Param("opportunityIds")
            Collection<UUID> opportunityIds
    );
}