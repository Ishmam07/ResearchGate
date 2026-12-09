package com.researchconnect.entity;

import com.researchconnect.enums.ProjectResponsibilityCategory;
import com.researchconnect.enums.ProjectResponsibilityStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name="research_project_responsibilities") @Getter @Setter @NoArgsConstructor
public class ResearchProjectResponsibility {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="assigned_to_user_id", nullable=false) private User assignee;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="created_by_user_id", nullable=false, updatable=false) private User createdBy;
    @Column(nullable=false, length=180) private String title;
    @Column(columnDefinition="text") private String description;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=40) private ProjectResponsibilityCategory category;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private ProjectResponsibilityStatus status=ProjectResponsibilityStatus.ASSIGNED;
    @Column(name="start_date") private LocalDate startDate;
    @Column(name="due_date") private LocalDate dueDate;
    @Column(name="accepted_at") private Instant acceptedAt;
    @Column(name="completed_at") private Instant completedAt;
    @Column(name="cancelled_at") private Instant cancelledAt;
    @Version @Column(nullable=false) private long version;
    @CreationTimestamp @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @UpdateTimestamp @Column(name="updated_at", nullable=false) private Instant updatedAt;
}
