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
