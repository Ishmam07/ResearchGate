package com.researchconnect.entity;

import com.researchconnect.enums.ProjectTaskPriority;
import com.researchconnect.enums.ProjectTaskStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name="research_project_tasks") @Getter @Setter @NoArgsConstructor
public class ResearchProjectTask {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="responsibility_id") private ResearchProjectResponsibility responsibility;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="milestone_id") private ResearchProjectMilestone milestone;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="assignee_user_id", nullable=false) private User assignee;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="created_by_user_id", nullable=false, updatable=false) private User createdBy;
    @Column(nullable=false, length=180) private String title;
    @Column(columnDefinition="text") private String description;
    @Column(columnDefinition="text") private String requirements;
    @Column(columnDefinition="text") private String deliverables;
    @Column(name="progress_percentage", nullable=false) private int progressPercentage=0;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=16) private ProjectTaskPriority priority=ProjectTaskPriority.MEDIUM;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private ProjectTaskStatus status=ProjectTaskStatus.TODO;
    @Column(name="blocked_reason", length=1000) private String blockedReason;
    @Column(name="start_date") private LocalDate startDate;
    @Column(name="due_date") private LocalDate dueDate;
    @Column(name="completed_at") private Instant completedAt;
    @Column(name="cancelled_at") private Instant cancelledAt;
    @Version @Column(nullable=false) private long version;
    @CreationTimestamp @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @UpdateTimestamp @Column(name="updated_at", nullable=false) private Instant updatedAt;
}
