
package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProject;
import com.researchconnect.enums.ResearchProjectStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectRepository
        extends JpaRepository<ResearchProject, UUID> {

    /*
     * Owner-scoped project listing.
     *
     * Supports:
     * - Optional lifecycle status filter.
     * - Optional title/research-area search.
     * - Database pagination.
     *
     * Only the authenticated owner's records are returned.
     */

    @EntityGraph(attributePaths = {
            "owner",
            "ownerAffiliation",
            "sourceOpportunity"
    })
    @Query(
            value = """
                    SELECT project
                    FROM ResearchProject project
                    WHERE project.owner.id = :ownerId

                      AND (
                          :status IS NULL
                          OR project.status = :status
                      )

                      AND (
                          :query IS NULL

                          OR LOWER(project.title)
                              LIKE LOWER(CONCAT('%', :query, '%'))

                          OR LOWER(COALESCE(project.researchArea, ''))
                              LIKE LOWER(CONCAT('%', :query, '%'))
                      )
                    """,
            countQuery = """
                    SELECT COUNT(project.id)
                    FROM ResearchProject project
                    WHERE project.owner.id = :ownerId

                      AND (
                          :status IS NULL
                          OR project.status = :status
                      )

                      AND (
                          :query IS NULL

                          OR LOWER(project.title)
                              LIKE LOWER(CONCAT('%', :query, '%'))

                          OR LOWER(COALESCE(project.researchArea, ''))
                              LIKE LOWER(CONCAT('%', :query, '%'))
                      )
                    """
    )
    Page<ResearchProject> findOwnedProjects(
            @Param("ownerId") UUID ownerId,
            @Param("status") ResearchProjectStatus status,
            @Param("query") String query,
            Pageable pageable
    );


    /*
     * Fetch one project only when it belongs to the owner.
     *
     * Used for ordinary detail/read operations.
     */

    @EntityGraph(attributePaths = {
            "owner",
            "ownerAffiliation",
            "sourceOpportunity",
            "recruitmentOpportunities"
    })
    Optional<ResearchProject> findByIdAndOwner_Id(
            UUID projectId,
            UUID ownerId
    );


    // Owner or ACTIVE team member may read a Project workspace.
    @EntityGraph(attributePaths = {
            "owner", "ownerAffiliation", "sourceOpportunity"
    })
    @Query("""
            SELECT project
            FROM ResearchProject project
            WHERE project.id = :projectId
              AND (
                    project.owner.id = :userId
                    OR EXISTS (
                        SELECT member.id FROM ResearchProjectMember member
                        WHERE member.project = project
                          AND member.member.id = :userId
                          AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
                          AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
                    )
              )
            """)
    Optional<ResearchProject> findReadableById(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId
    );

    /** Locks a Project row while an Owner or active member performs collaboration writes. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT project FROM ResearchProject project
            WHERE project.id = :projectId
              AND (
                    project.owner.id = :userId
                    OR EXISTS (
                        SELECT member.id FROM ResearchProjectMember member
                        WHERE member.project = project
                          AND member.member.id = :userId
                          AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
                          AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
                    )
              )
            """)
    Optional<ResearchProject> findReadableByIdForUpdate(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId
    );

    @EntityGraph(attributePaths = {"owner", "ownerAffiliation", "sourceOpportunity"})
    @Query(
            value = """
                    SELECT project FROM ResearchProject project
                    WHERE EXISTS (
                        SELECT member.id FROM ResearchProjectMember member
                        WHERE member.project = project
                          AND member.member.id = :memberId
                          AND member.status IN (
                              com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE,
                              com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
                          )
                          AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
                    )
                      AND (:status IS NULL OR project.status = :status)
                      AND (:query IS NULL OR LOWER(project.title) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(COALESCE(project.researchArea, '')) LIKE LOWER(CONCAT('%', :query, '%')))
                    """,
            countQuery = """
                    SELECT COUNT(project.id) FROM ResearchProject project
                    WHERE EXISTS (
                        SELECT member.id FROM ResearchProjectMember member
                        WHERE member.project = project
                          AND member.member.id = :memberId
                          AND member.status IN (
                              com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE,
                              com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
                          )
                          AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
                    )
                      AND (:status IS NULL OR project.status = :status)
                      AND (:query IS NULL OR LOWER(project.title) LIKE LOWER(CONCAT('%', :query, '%'))
                           OR LOWER(COALESCE(project.researchArea, '')) LIKE LOWER(CONCAT('%', :query, '%')))
                    """
    )
    Page<ResearchProject> findSharedProjects(
            @Param("memberId") UUID memberId,
            @Param("status") ResearchProjectStatus status,
            @Param("query") String query,
            Pageable pageable
    );

    /*
     * Lock an owned project before state-changing operations.
     *
     * Prevents concurrent lifecycle changes from silently
     * overwriting one another.
     */

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT project
            FROM ResearchProject project
            WHERE project.id = :projectId
              AND project.owner.id = :ownerId
            """)
    Optional<ResearchProject> findOwnedByIdForUpdate(
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId
    );


    /*
     * Find a project created from an originating opportunity.
     *
     * The owner condition provides an additional ownership check.
     */

    Optional<ResearchProject> findBySourceOpportunity_IdAndOwner_Id(
            UUID opportunityId,
            UUID ownerId
    );


    /*
     * Pre-check for duplicate opportunity-to-project conversion.
     *
     * The database unique index remains the final protection
     * against concurrent duplicate creation.
     */

    boolean existsBySourceOpportunity_Id(
            UUID opportunityId
    );


    /*
     * Owner-specific dashboard counts.
     */

    long countByOwner_Id(UUID ownerId);

    long countByOwner_IdAndStatus(
            UUID ownerId,
            ResearchProjectStatus status
    );
}
