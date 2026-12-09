package com.researchconnect.entity;

import com.researchconnect.enums.CollaborationEmailEventType;
import com.researchconnect.enums.NotificationDeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "collaboration_email_outbox")
@Getter
@Setter
@NoArgsConstructor
public class CollaborationEmailOutbox {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40, updatable = false)
    private CollaborationEmailEventType eventType;

    @Column(name = "event_status", length = 20, updatable = false)
    private String eventStatus;

    @Column(name = "recipient_user_id", nullable = false, updatable = false)
    private UUID recipientUserId;

    @Column(name = "actor_user_id", nullable = false, updatable = false)
    private UUID actorUserId;

    @Column(name = "recipient_email", nullable = false, length = 320)
    private String recipientEmail;

    @Column(name = "recipient_username", nullable = false, length = 32)
    private String recipientUsername;

    @Column(name = "actor_username", nullable = false, length = 32)
    private String actorUsername;

    @Column(name = "opportunity_id", updatable = false)
    private UUID opportunityId;

    @Column(name = "project_id", updatable = false)
    private UUID projectId;

    @Column(name = "project_title", length = 180, updatable = false)
    private String projectTitle;

    @Column(name = "application_id", updatable = false)
    private UUID applicationId;

    @Column(name = "invitation_id", updatable = false)
    private UUID invitationId;

    @Column(name = "opportunity_title", length = 180, updatable = false)
    private String opportunityTitle;

    @Column(name = "opportunity_role_name", length = 100, updatable = false)
    private String opportunityRoleName;

    @Column(name = "related_record_type", length = 32)
    private String relatedRecordType;

    @Column(name = "related_record_id")
    private UUID relatedRecordId;

    @Column(name = "related_record_title", length = 180)
    private String relatedRecordTitle;

    @Column(name = "notification_detail", length = 500)
    private String notificationDetail;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 20)
    private NotificationDeliveryStatus deliveryStatus = NotificationDeliveryStatus.PENDING;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
