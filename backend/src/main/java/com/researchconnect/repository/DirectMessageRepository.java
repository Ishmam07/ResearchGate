package com.researchconnect.repository;

import com.researchconnect.entity.DirectMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface DirectMessageRepository extends JpaRepository<DirectMessage, UUID> {

    Page<DirectMessage> findByConversation_IdOrderByCreatedAtAscIdAsc(
            UUID conversationId,
            Pageable pageable
    );

    long countByConversation_Id(UUID conversationId);

    /** Counts unread incoming messages across every currently accessible conversation. */
    @Query("""
            SELECT COUNT(message)
            FROM DirectMessage message
            JOIN message.conversation conversation
            LEFT JOIN conversation.application application
            WHERE (conversation.applicant.id = :userId OR conversation.owner.id = :userId)
              AND message.sender.id <> :userId
              AND message.readAt IS NULL
              AND (conversation.project IS NOT NULL OR (
                    application.id IS NOT NULL
                    AND application.status = com.researchconnect.enums.OpportunityApplicationStatus.ACCEPTED
              ))
              AND (conversation.project IS NULL OR EXISTS (
                    SELECT member.id FROM ResearchProjectMember member
                    WHERE member.project = conversation.project
                      AND member.member.id = conversation.applicant.id
                      AND member.status = com.researchconnect.enums.ResearchProjectMembershipStatus.ACTIVE
                      AND member.member.accountStatus = com.researchconnect.enums.AccountStatus.ACTIVE
              ))
            """)
    long countUnreadForParticipant(@Param("userId") UUID userId);

    long countByConversation_IdAndSender_IdNotAndReadAtIsNull(
            UUID conversationId,
            UUID participantUserId
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE DirectMessage message
            SET message.readAt = :readAt
            WHERE message.conversation.id = :conversationId
              AND message.sender.id <> :readerId
              AND message.readAt IS NULL
            """)
    int markIncomingMessagesRead(
            @Param("conversationId") UUID conversationId,
            @Param("readerId") UUID readerId,
            @Param("readAt") Instant readAt
    );

    java.util.Optional<DirectMessage> findTopByConversation_IdOrderByCreatedAtDescIdDesc(
            UUID conversationId
    );
}
