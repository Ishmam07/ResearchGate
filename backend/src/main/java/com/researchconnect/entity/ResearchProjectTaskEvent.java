package com.researchconnect.entity;

import com.researchconnect.enums.ProjectTaskEventType;
import com.researchconnect.enums.ProjectTaskStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_task_events") @Getter @Setter @NoArgsConstructor
public class ResearchProjectTaskEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="task_id", nullable=false, updatable=false) private ResearchProjectTask task;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="actor_user_id", nullable=false, updatable=false) private User actor;
    @Enumerated(EnumType.STRING) @Column(name="event_type", nullable=false, length=20, updatable=false) private ProjectTaskEventType eventType;
    @Enumerated(EnumType.STRING) @Column(name="from_status", length=20, updatable=false) private ProjectTaskStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(name="to_status", length=20, updatable=false) private ProjectTaskStatus toStatus;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="previous_assignee_user_id", updatable=false) private User previousAssignee;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="new_assignee_user_id", updatable=false) private User newAssignee;
    @Column(columnDefinition="text", updatable=false) private String detail;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
}
