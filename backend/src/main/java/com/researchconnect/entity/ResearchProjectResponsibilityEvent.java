package com.researchconnect.entity;

import com.researchconnect.enums.ProjectResponsibilityEventType;
import com.researchconnect.enums.ProjectResponsibilityStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_responsibility_events") @Getter @Setter @NoArgsConstructor
public class ResearchProjectResponsibilityEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="responsibility_id", nullable=false, updatable=false) private ResearchProjectResponsibility responsibility;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="actor_user_id", nullable=false, updatable=false) private User actor;
    @Enumerated(EnumType.STRING) @Column(name="event_type", nullable=false, length=24, updatable=false) private ProjectResponsibilityEventType eventType;
    @Enumerated(EnumType.STRING) @Column(name="from_status", length=20, updatable=false) private ProjectResponsibilityStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name="to_status", length=20, updatable=false) private ProjectResponsibilityStatus toStatus;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="previous_assignee_user_id", updatable=false) private User previousAssignee;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="new_assignee_user_id", updatable=false) private User newAssignee;
    @Column(columnDefinition="text", updatable=false) private String detail;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
}
