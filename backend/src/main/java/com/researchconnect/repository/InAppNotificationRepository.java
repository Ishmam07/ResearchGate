package com.researchconnect.repository;

import com.researchconnect.entity.InAppNotification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface InAppNotificationRepository extends JpaRepository<InAppNotification, UUID> {

    @EntityGraph(attributePaths = "actor")
    Page<InAppNotification> findByRecipient_IdOrderByCreatedAtDescIdDesc(
            UUID recipientId, Pageable pageable
    );

    @EntityGraph(attributePaths = "actor")
    Page<InAppNotification> findByRecipient_IdAndReadAtIsNullOrderByCreatedAtDescIdDesc(
            UUID recipientId, Pageable pageable
    );

    @EntityGraph(attributePaths = "actor")
    Optional<InAppNotification> findByIdAndRecipient_Id(UUID notificationId, UUID recipientId);

    long countByRecipient_IdAndReadAtIsNull(UUID recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE InAppNotification notification
               SET notification.readAt = :readAt
             WHERE notification.recipient.id = :recipientId
               AND notification.readAt IS NULL
            """)
    int markAllReadByRecipient(
            @Param("recipientId") UUID recipientId,
            @Param("readAt") Instant readAt
    );
}
