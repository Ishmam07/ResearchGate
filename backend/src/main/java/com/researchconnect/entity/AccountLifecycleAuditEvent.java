package com.researchconnect.entity;

import com.researchconnect.enums.AccountLifecycleActionType;
import com.researchconnect.enums.AccountStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account_lifecycle_audit_events")
@Getter
@Setter
@NoArgsConstructor
public class AccountLifecycleAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "actor_user_id",
            nullable = false,
            updatable = false
    )
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "target_user_id",
            nullable = false,
            updatable = false
    )
    private User target;

    @Column(
            name = "actor_username_snapshot",
            nullable = false,
            length = 32,
            updatable = false
    )
    private String actorUsernameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "action_type",
            nullable = false,
            length = 40,
            updatable = false
    )
    private AccountLifecycleActionType actionType;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "previous_status",
            nullable = false,
            length = 20,
            updatable = false
    )
    private AccountStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "new_status",
            nullable = false,
            length = 20,
            updatable = false
    )
    private AccountStatus newStatus;

    @Column(
            name = "reason",
            nullable = false,
            columnDefinition = "text",
            updatable = false
    )
    private String reason;

    @CreationTimestamp
    @Column(
            name = "occurred_at",
            nullable = false,
            updatable = false
    )
    private Instant occurredAt;
}