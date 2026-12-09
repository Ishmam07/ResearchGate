package com.researchconnect.entity;

import com.researchconnect.enums.ProjectContributionEventType;
import com.researchconnect.enums.ProjectContributionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_contribution_events") @Getter @Setter @NoArgsConstructor
public class ResearchProjectContributionEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="contribution_id", nullable=false, updatable=false) private ResearchProjectContribution contribution;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="actor_user_id", nullable=false, updatable=false) private User actor;
    @Enumerated(EnumType.STRING) @Column(name="event_type", nullable=false, length=24, updatable=false) private ProjectContributionEventType eventType;
    @Enumerated(EnumType.STRING) @Column(name="from_status", length=20, updatable=false) private ProjectContributionStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name="to_status", length=20, updatable=false) private ProjectContributionStatus toStatus;
    @Column(columnDefinition="text", updatable=false) private String detail;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
}
