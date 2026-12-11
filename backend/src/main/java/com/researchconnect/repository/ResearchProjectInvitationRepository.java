package com.researchconnect.repository;

import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearchProjectInvitationRepository
        extends JpaRepository<ResearchProjectInvitation, UUID> {

    boolean existsByProject_IdAndInvitee_IdAndStatus(
            UUID projectId, UUID inviteeId, ResearchProjectInvitationStatus status
    );

    boolean existsByProject_IdAndInvitee_IdAndStatusIn(
            UUID projectId, UUID inviteeId, List<ResearchProjectInvitationStatus> statuses
    );

    @EntityGraph(attributePaths = {"project", "inviter", "invitee", "inviteeAffiliation"})
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.invitee.id = :inviteeId
              AND (:status IS NULL OR invitation.status = :status)
            """)
    Page<ResearchProjectInvitation> findIncomingInvitations(
            @Param("inviteeId") UUID inviteeId,
            @Param("status") ResearchProjectInvitationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"project", "inviter", "invitee", "inviteeAffiliation"})
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.project.id = :projectId
              AND invitation.inviter.id = :ownerId
              AND (:status IS NULL OR invitation.status = :status)
            """)
    Page<ResearchProjectInvitation> findProjectInvitations(
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId,
            @Param("status") ResearchProjectInvitationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"project", "inviter", "invitee", "inviteeAffiliation"})
    @Query("""
        SELECT invitation FROM ResearchProjectInvitation invitation
        WHERE invitation.inviter.id = :ownerId
          AND (:status IS NULL OR invitation.status = :status)
        """)
    Page<ResearchProjectInvitation> findSentInvitations(
            @Param("ownerId") UUID ownerId,
            @Param("status") ResearchProjectInvitationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"project", "inviter", "invitee", "inviteeAffiliation"})
    Optional<ResearchProjectInvitation> findByIdAndInvitee_Id(UUID id, UUID inviteeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.id = :invitationId AND invitation.invitee.id = :inviteeId
            """)
    Optional<ResearchProjectInvitation> findByIdAndInviteeForUpdate(
            @Param("invitationId") UUID invitationId,
            @Param("inviteeId") UUID inviteeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.id = :invitationId
              AND invitation.project.id = :projectId
              AND invitation.inviter.id = :ownerId
            """)
    Optional<ResearchProjectInvitation> findByIdAndOwnerForUpdate(
            @Param("invitationId") UUID invitationId,
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.project.id = :projectId
              AND invitation.invitee.id = :inviteeId
              AND invitation.status = com.researchconnect.enums.ResearchProjectInvitationStatus.PENDING
            ORDER BY invitation.id ASC
            """)
    List<ResearchProjectInvitation> findPendingByProjectAndInviteeForUpdate(
            @Param("projectId") UUID projectId,
            @Param("inviteeId") UUID inviteeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation FROM ResearchProjectInvitation invitation
            WHERE invitation.project.id = :projectId
              AND invitation.status = com.researchconnect.enums.ResearchProjectInvitationStatus.PENDING
            ORDER BY invitation.id ASC
            """)
    List<ResearchProjectInvitation> findPendingByProjectForUpdate(
            @Param("projectId") UUID projectId
    );
}
