package com.researchconnect.repository;

import com.researchconnect.entity.AffiliationVerificationEmailOutbox;
import com.researchconnect.enums.NotificationDeliveryStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AffiliationVerificationEmailOutboxRepository
        extends JpaRepository<AffiliationVerificationEmailOutbox, UUID> {

    Optional<AffiliationVerificationEmailOutbox>
    findByVerificationRecord_Id(UUID verificationRecordId);

    @Query("""
            SELECT notification.id
            FROM AffiliationVerificationEmailOutbox notification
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
            FROM AffiliationVerificationEmailOutbox notification
            WHERE notification.id = :notificationId
            """)
    Optional<AffiliationVerificationEmailOutbox> findByIdForUpdate(
            @Param("notificationId") UUID notificationId
    );

    @Modifying
    @Query("""
            DELETE FROM AffiliationVerificationEmailOutbox notification
            WHERE notification.deliveryStatus IN (
                com.researchconnect.enums.NotificationDeliveryStatus.SENT,
                com.researchconnect.enums.NotificationDeliveryStatus.DEAD
            )
              AND notification.createdAt < :createdBefore
            """)
    int deleteTerminalNotificationsCreatedBefore(
            @Param("createdBefore") Instant createdBefore
    );
}
