package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectMemberRepository extends JpaRepository<ResearchProjectMember, UUID> {

    boolean existsByProject_IdAndMember_IdAndStatus(
            UUID projectId, UUID memberId, ResearchProjectMembershipStatus status
    );

    boolean existsByProject_IdAndMember_IdAndStatusIn(
            UUID projectId, UUID memberId, Collection<ResearchProjectMembershipStatus> statuses
    );

    @EntityGraph(attributePaths = {"project"})
    List<ResearchProjectMember> findByProject_IdInAndMember_IdAndStatusIn(
            Collection<UUID> projectIds, UUID memberId,
            Collection<ResearchProjectMembershipStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
            ORDER BY member.joinedAt ASC, member.id ASC
            """)
    List<ResearchProjectMember> findWaitingForPublishByProjectIdForUpdate(
            @Param("projectId") UUID projectId
    );

    long countByProject_IdAndMember_IdAndStatus(
            UUID projectId, UUID memberId, ResearchProjectMembershipStatus status
    );

    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "opportunityInvitation", "application", "opportunity", "opportunityRole", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
              AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
            ORDER BY member.joinedAt ASC, member.id ASC
            """)
    List<ResearchProjectMember> findActiveMembersByProjectId(@Param("projectId") UUID projectId);

    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "opportunityInvitation", "application", "opportunity", "opportunityRole", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.status IN (
                com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE,
                com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
              )
              AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
            ORDER BY member.joinedAt ASC, member.id ASC
            """)
    List<ResearchProjectMember> findCurrentMembersByProjectId(@Param("projectId") UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "opportunityInvitation", "application", "opportunity", "opportunityRole", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.member.id = :memberUserId
              AND member.status IN (
                com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE,
                com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
              )
            """)
    Optional<ResearchProjectMember> findCurrentMembershipForUpdate(
            @Param("projectId") UUID projectId,
            @Param("memberUserId") UUID memberUserId
    );


    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "opportunityInvitation", "application", "opportunity", "opportunityRole", "project"})
    Optional<ResearchProjectMember> findByIdAndProject_IdAndStatusIn(
            UUID memberId, UUID projectId, Collection<ResearchProjectMembershipStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"member", "memberAffiliation", "invitation", "opportunityInvitation", "application", "opportunity", "opportunityRole", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.id = :memberId
              AND member.project.id = :projectId
              AND member.status IN (
                com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE,
                com.researchconnect.enums.ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
              )
            """)
    Optional<ResearchProjectMember> findCurrentMemberForUpdate(
            @Param("memberId") UUID memberId,
            @Param("projectId") UUID projectId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.id = :memberId
              AND member.project.id = :projectId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
            """)
    Optional<ResearchProjectMember> findActiveMemberForTaskReviewRoleForUpdate(
            @Param("memberId") UUID memberId,
            @Param("projectId") UUID projectId
    );

    // Active memberships backing Project-based Direct Messages.
    // The locking variant serializes thread creation against member removal.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"member", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.member.id = :memberUserId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
              AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
            """)
    Optional<ResearchProjectMember> findActiveMembershipForUpdate(
            @Param("projectId") UUID projectId,
            @Param("memberUserId") UUID memberUserId
    );

    @EntityGraph(attributePaths = {"member", "project"})
    @Query("""
            SELECT member FROM ResearchProjectMember member
            WHERE member.project.id = :projectId
              AND member.member.id = :memberUserId
              AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
              AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
            """)
    Optional<ResearchProjectMember> findActiveMembership(
            @Param("projectId") UUID projectId,
            @Param("memberUserId") UUID memberUserId
    );
}
