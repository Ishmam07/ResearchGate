package com.researchconnect.repository;

import com.researchconnect.entity.CollaborationEmailOutbox;
import com.researchconnect.enums.NotificationDeliveryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CollaborationEmailOutboxRepository
        extends JpaRepository<CollaborationEmailOutbox, UUID> {

    @Query("""
            SELECT notification.id
            FROM CollaborationEmailOutbox notification
            WHERE notification.deliveryStatus =
                com.researchconnect.enums.NotificationDeliveryStatus.PENDING
              AND notification.nextAttemptAt <= :now
            ORDER BY notification.nextAttemptAt ASC, notification.createdAt ASC
            """)
    List<UUID> findDueNotificationIds(
            @Param("now") Instant now,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT notification
            FROM CollaborationEmailOutbox notification
            WHERE notification.id = :notificationId
            """)
    Optional<CollaborationEmailOutbox> findByIdForUpdate(
            @Param("notificationId") UUID notificationId
    );

    @Modifying
    @Query("""
            DELETE FROM CollaborationEmailOutbox notification
            WHERE notification.deliveryStatus IN (
                com.researchconnect.enums.NotificationDeliveryStatus.SENT,
                com.researchconnect.enums.NotificationDeliveryStatus.DEAD
            )
              AND notification.createdAt < :createdBefore
            """)
    int deleteTerminalNotificationsCreatedBefore(
            @Param("createdBefore") Instant createdBefore
    );

    long countByEventTypeAndDeliveryStatus(
            com.researchconnect.enums.CollaborationEmailEventType eventType,
            NotificationDeliveryStatus deliveryStatus
    );
}
