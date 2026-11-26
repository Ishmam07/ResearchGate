package com.researchconnect.repository;

import com.researchconnect.entity.ResearcherProfileFocusArea;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ResearcherProfileFocusAreaRepository
        extends JpaRepository<ResearcherProfileFocusArea, UUID> {

    // Load all focus areas for a page of researcher profiles.
    // This avoids executing a separate query for each researcher.

    @Query("""
            SELECT focusArea
            FROM ResearcherProfileFocusArea focusArea
            WHERE focusArea.researcherProfile.userId IN :userIds

            ORDER BY
                focusArea.researcherProfile.userId ASC,
                focusArea.category ASC,
                focusArea.displayOrder ASC,
                focusArea.name ASC
            """)
    List<ResearcherProfileFocusArea> findAllForResearcherProfiles(
            @Param("userIds") List<UUID> userIds
    );
}