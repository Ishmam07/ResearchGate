package com.researchconnect.repository;

import java.util.List;

import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.enums.OpportunityInvitationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface OpportunityInvitationRepository
        extends JpaRepository<OpportunityInvitation, UUID> {

    boolean existsByOpportunity_IdAndInvitee_IdAndStatusIn(
            UUID opportunityId,
            UUID inviteeId,
            Collection<OpportunityInvitationStatus> statuses
    );

    List<OpportunityInvitation> findAllByOpportunity_IdAndStatus(
            UUID opportunityId,
            OpportunityInvitationStatus status
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "inviter",
            "invitee",
            "inviteeAffiliation"
    })
    @Query("""
            SELECT invitation
            FROM OpportunityInvitation invitation
            WHERE invitation.invitee.id = :inviteeId
              AND (:status IS NULL OR invitation.status = :status)
            """)
    Page<OpportunityInvitation> findIncomingInvitations(
            @Param("inviteeId") UUID inviteeId,
            @Param("status") OpportunityInvitationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "inviter",
            "invitee",
            "inviteeAffiliation"
    })
    @Query("""
            SELECT invitation
            FROM OpportunityInvitation invitation
            WHERE invitation.opportunity.id = :opportunityId
              AND invitation.inviter.id = :inviterId
              AND (:status IS NULL OR invitation.status = :status)
            """)
    Page<OpportunityInvitation> findOpportunityInvitations(
            @Param("opportunityId") UUID opportunityId,
            @Param("inviterId") UUID inviterId,
            @Param("status") OpportunityInvitationStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "inviter",
            "invitee",
            "inviteeAffiliation"
    })
    Optional<OpportunityInvitation> findByIdAndInvitee_Id(
            UUID invitationId,
            UUID inviteeId
    );

    @EntityGraph(attributePaths = {
            "opportunity",
            "opportunityRole",
            "inviter",
            "invitee",
            "inviteeAffiliation"
    })
    Optional<OpportunityInvitation> findByIdAndOpportunity_IdAndInviter_Id(
            UUID invitationId,
            UUID opportunityId,
            UUID inviterId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation
            FROM OpportunityInvitation invitation
            WHERE invitation.id = :invitationId
              AND invitation.invitee.id = :inviteeId
            """)
    Optional<OpportunityInvitation> findByIdAndInviteeForUpdate(
            @Param("invitationId") UUID invitationId,
            @Param("inviteeId") UUID inviteeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation
            FROM OpportunityInvitation invitation
            WHERE invitation.opportunity.researchProject.id = :projectId
              AND invitation.invitee.id = :inviteeId
              AND invitation.status = com.researchconnect.enums.OpportunityInvitationStatus.PENDING
            ORDER BY invitation.id ASC
            """)
    List<OpportunityInvitation> findPendingByProjectAndInviteeForUpdate(
            @Param("projectId") UUID projectId,
            @Param("inviteeId") UUID inviteeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT invitation
            FROM OpportunityInvitation invitation
            WHERE invitation.id = :invitationId
              AND invitation.opportunity.id = :opportunityId
              AND invitation.inviter.id = :inviterId
            """)
    Optional<OpportunityInvitation> findByIdAndOwnerForUpdate(
            @Param("invitationId") UUID invitationId,
            @Param("opportunityId") UUID opportunityId,
            @Param("inviterId") UUID inviterId
    );
}
