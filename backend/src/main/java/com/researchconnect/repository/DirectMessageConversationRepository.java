package com.researchconnect.repository;

import com.researchconnect.entity.DirectMessageConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface DirectMessageConversationRepository
        extends JpaRepository<DirectMessageConversation, UUID> {

    Optional<DirectMessageConversation> findByApplication_Id(UUID applicationId);

    long countByApplication_Id(UUID applicationId);

    Optional<DirectMessageConversation> findByProject_IdAndApplicant_Id(UUID projectId, UUID memberUserId);

    @Query("select account.id from User account where account.username = :username")
    Optional<UUID> findUserIdByUsername(@Param("username") String username);

    @Query("""
            SELECT DISTINCT CASE
                WHEN conversation.applicant.id = :userId THEN conversation.owner.username
                ELSE conversation.applicant.username
            END
            FROM DirectMessageConversation conversation
            LEFT JOIN conversation.application app
            WHERE (conversation.applicant.id = :userId OR conversation.owner.id = :userId)
              AND (conversation.project IS NULL OR EXISTS (
                    SELECT member.id FROM ResearchProjectMember member
                    WHERE member.project = conversation.project
                      AND member.member.id = conversation.applicant.id
                      AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
                      AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
              ))
              AND (conversation.project IS NOT NULL OR (
                    app.id IS NOT NULL
                    AND app.status = com.researchconnect.enums.OpportunityApplicationStatus.ACCEPTED
              ))
            """)
    java.util.List<String> findPeerUsernames(@Param("userId") UUID userId);

    long countByProject_IdAndApplicant_Id(UUID projectId, UUID memberUserId);

    @EntityGraph(attributePaths = {
            "application", "application.opportunity", "project", "applicant", "owner"
    })
    @Query("""
            SELECT conversation
            FROM DirectMessageConversation conversation
            LEFT JOIN conversation.application application
            WHERE (conversation.applicant.id = :userId OR conversation.owner.id = :userId)
              AND (conversation.project IS NULL OR EXISTS (
                    SELECT member.id FROM ResearchProjectMember member
                    WHERE member.project = conversation.project
                      AND member.member.id = conversation.applicant.id
                      AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
                      AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
              ))
              AND (conversation.project IS NOT NULL OR (
                    application.id IS NOT NULL
                    AND application.status = com.researchconnect.enums.OpportunityApplicationStatus.ACCEPTED
              ))
            ORDER BY COALESCE(conversation.lastMessageAt, conversation.createdAt) DESC,
                     conversation.id DESC
            """)
    Page<DirectMessageConversation> findAllForParticipant(
            @Param("userId") UUID userId,
            Pageable pageable
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {
            "application", "application.opportunity", "project", "applicant", "owner"
    })
    @Query("""
            SELECT conversation
            FROM DirectMessageConversation conversation
            WHERE conversation.id = :conversationId
              AND (conversation.applicant.id = :userId OR conversation.owner.id = :userId)
            """)
    Optional<DirectMessageConversation> findParticipantConversationForUpdate(
            @Param("conversationId") UUID conversationId,
            @Param("userId") UUID userId
    );

    @EntityGraph(attributePaths = {
            "application", "application.opportunity", "project", "applicant", "owner"
    })
    @Query("""
            SELECT conversation
            FROM DirectMessageConversation conversation
            WHERE conversation.id = :conversationId
              AND (conversation.applicant.id = :userId OR conversation.owner.id = :userId)
            """)
    Optional<DirectMessageConversation> findParticipantConversation(
            @Param("conversationId") UUID conversationId,
            @Param("userId") UUID userId
    );
}
