package com.researchconnect.repository;

import com.researchconnect.entity.SavedItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SavedItemRepository extends JpaRepository<SavedItem, UUID> {

    boolean existsByUser_IdAndOpportunity_Id(UUID userId, UUID opportunityId);

    boolean existsByUser_IdAndResearcher_UserId(UUID userId, UUID researcherUserId);

    @EntityGraph(attributePaths = {
            "opportunity", "opportunity.creator", "researcher", "researcher.user"
    })
    Page<SavedItem> findByUser_IdOrderByCreatedAtDescIdDesc(
            UUID userId,
            Pageable pageable
    );

    Optional<SavedItem> findByIdAndUser_Id(UUID savedItemId, UUID userId);
}
