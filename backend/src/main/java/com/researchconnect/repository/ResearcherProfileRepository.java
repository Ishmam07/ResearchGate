package com.researchconnect.repository;

import com.researchconnect.entity.ResearcherProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ResearcherProfileRepository
        extends JpaRepository<ResearcherProfile, UUID> {

    @EntityGraph(attributePaths = "focusAreas")
    Optional<ResearcherProfile> findWithFocusAreasByUserId(UUID userId);

    @EntityGraph(attributePaths = "availabilities")
    Optional<ResearcherProfile> findWithAvailabilitiesByUserId(UUID userId);
}