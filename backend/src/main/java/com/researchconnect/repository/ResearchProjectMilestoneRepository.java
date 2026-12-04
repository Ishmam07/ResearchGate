
package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProjectMilestone;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectMilestoneRepository
        extends JpaRepository<ResearchProjectMilestone, UUID> {

    /*
     * Return milestones only when the parent project belongs
     * to the authenticated owner.
     *
     * Stable ordering:
     * displayOrder -> createdAt -> id.
     */

    List<ResearchProjectMilestone>
    findAllByProject_IdAndProject_Owner_IdOrderByDisplayOrderAscCreatedAtAscIdAsc(
            UUID projectId,
            UUID ownerId
    );


    /*
     * Find one milestone through its exact project and owner.
     */

    Optional<ResearchProjectMilestone>
    findByIdAndProject_IdAndProject_Owner_Id(
            UUID milestoneId,
            UUID projectId,
            UUID ownerId
    );


    /*
     * Lock a milestone before changing its state.
     *
     * Ownership is checked through the parent project
     * in the same database query.
     */

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT milestone
            FROM ResearchProjectMilestone milestone
            JOIN milestone.project project
            WHERE milestone.id = :milestoneId
              AND project.id = :projectId
              AND project.owner.id = :ownerId
            """)
    Optional<ResearchProjectMilestone> findOwnedMilestoneForUpdate(
            @Param("milestoneId") UUID milestoneId,
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId
    );


    /*
     * Count only milestones belonging to the owner's project.
     */

    long countByProject_IdAndProject_Owner_Id(
            UUID projectId,
            UUID ownerId
    );
}
