package com.researchconnect.entity;

import com.researchconnect.enums.ProjectContributionCategory;
import com.researchconnect.enums.ProjectContributionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Table(name="research_project_contributions") @Getter @Setter @NoArgsConstructor
public class ResearchProjectContribution {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="contributor_user_id", nullable=false, updatable=false) private User contributor;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="related_task_id") private ResearchProjectTask relatedTask;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="related_responsibility_id") private ResearchProjectResponsibility relatedResponsibility;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="related_milestone_id") private ResearchProjectMilestone relatedMilestone;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=32) private ProjectContributionCategory category;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private ProjectContributionStatus status=ProjectContributionStatus.SUBMITTED;
    @Column(nullable=false, length=180) private String title;
    @Column(nullable=false, columnDefinition="text") private String description;
    @Column(name="contribution_date", nullable=false) private LocalDate contributionDate;
    @Column(name="evidence_reference", length=500) private String evidenceReference;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="reviewed_by_user_id") private User reviewedBy;
    @Column(name="reviewed_at") private Instant reviewedAt;
    @Column(name="review_comment", length=1000) private String reviewComment;
    @Column(name="dispute_reason", length=1500) private String disputeReason;
    @Column(name="disputed_at") private Instant disputedAt;
    @Version @Column(nullable=false) private long version;
    @CreationTimestamp @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @UpdateTimestamp @Column(name="updated_at", nullable=false) private Instant updatedAt;
}
