package com.researchconnect.repository;

import com.researchconnect.entity.OpportunityFocusArea;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OpportunityFocusAreaRepository
        extends JpaRepository<OpportunityFocusArea, UUID> {

    List<OpportunityFocusArea>
    findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(
            UUID opportunityId
    );

    List<OpportunityFocusArea>
    findAllByOpportunityRole_IdOrderByDisplayOrderAscIdAsc(
            UUID opportunityRoleId
    );

    // Bulk-load general and role-specific requirements.
    // Fetch role references to avoid lazy-loading queries.

    @EntityGraph(attributePaths = "opportunityRole")
    @Query("""
            SELECT focusArea
            FROM OpportunityFocusArea focusArea
            WHERE focusArea.opportunity.id IN :opportunityIds
            ORDER BY focusArea.opportunity.id ASC,
                     focusArea.displayOrder ASC,
                     focusArea.id ASC
            """)
    List<OpportunityFocusArea> findAllForOpportunities(
            @Param("opportunityIds")
            Collection<UUID> opportunityIds
    );
}