package com.researchconnect.entity;

import com.researchconnect.enums.ProjectTaskSubmissionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "research_project_task_submissions")
@Getter @Setter @NoArgsConstructor
public class ResearchProjectTaskSubmission {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private ResearchProjectTask task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private ResearchProject project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by_user_id", nullable = false, updatable = false)
    private User submittedBy;

    @Column(name = "progress_percentage", nullable = false)
    private int progressPercentage;

    @Column(name = "update_summary", nullable = false, columnDefinition = "text")
    private String updateSummary;

    @Column(name = "evidence_reference", length = 1000)
    private String evidenceReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 24)
    private ProjectTaskSubmissionStatus reviewStatus = ProjectTaskSubmissionStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_user_id")
    private User reviewedBy;

    @Column(name = "review_comment", columnDefinition = "text")
    private String reviewComment;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
