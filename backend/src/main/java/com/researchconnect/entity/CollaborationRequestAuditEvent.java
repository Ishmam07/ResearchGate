package com.researchconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable history of state transitions for collaboration requests.
 *
 * Exactly one request reference is populated for every event. Updates and
 * deletes are intentionally not exposed by the corresponding repository.
 */
@Entity
@Table(name = "collaboration_request_audit_events")
@Getter
@Setter
@NoArgsConstructor
public class CollaborationRequestAuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opportunity_application_id", updatable = false)
    private OpportunityApplication opportunityApplication;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opportunity_invitation_id", updatable = false)
    private OpportunityInvitation opportunityInvitation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_project_invitation_id", updatable = false)
    private ResearchProjectInvitation researchProjectInvitation;

    @Column(name = "from_status", length = 30, updatable = false)
    private String fromStatus;

    @Column(name = "to_status", nullable = false, length = 30, updatable = false)
    private String toStatus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false, updatable = false)
    private User actor;

    @Column(
            name = "actor_username_snapshot",
            nullable = false,
            length = 32,
            updatable = false
    )
    private String actorUsernameSnapshot;

    @Column(name = "note", columnDefinition = "text", updatable = false)
    private String note;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;
}
