package com.researchconnect.entity;

import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityVisibility;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "research_opportunities")
@Getter
@Setter
@NoArgsConstructor
public class ResearchOpportunity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // The user who owns and created this opportunity.

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "creator_user_id",
            nullable = false,
            updatable = false
    )
    private User creator;

    // Exact affiliation selected by the creator.
    // PostgreSQL composite FK guarantees ownership consistency.

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "creator_affiliation_id",
            nullable = false,
            updatable = false
    )
    private Affiliation creatorAffiliation;

    // Optional project context for recruitment campaigns initiated from a
    // private Project Workspace. The database enforces matching owner and
    // affiliation through a composite foreign key.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_project_id")
    private ResearchProject researchProject;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "summary", length = 600)
    private String summary;

    @Column(name = "abstract_text", columnDefinition = "text")
    private String abstractText;

    @Column(name = "problem_statement", columnDefinition = "text")
    private String problemStatement;

    @Column(name = "research_area", length = 150)
    private String researchArea;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_stage", length = 30)
    private OpportunityProjectStage projectStage;

    @Column(name = "expected_tasks", columnDefinition = "text")
    private String expectedTasks;

    @Column(name = "expected_deliverables", columnDefinition = "text")
    private String expectedDeliverables;

    @Column(
            name = "expected_commitment_hours_per_week",
            precision = 5,
            scale = 2
    )
    private BigDecimal expectedCommitmentHoursPerWeek;

    @Column(name = "duration_weeks")
    private Integer durationWeeks;

    @Column(name = "expected_start_date")
    private LocalDate expectedStartDate;

    @Column(name = "application_deadline_at")
    private Instant applicationDeadlineAt;

    @Column(name = "credit_expectations", columnDefinition = "text")
    private String creditExpectations;

    @Column(name = "data_access_restrictions", columnDefinition = "text")
    private String dataAccessRestrictions;

    @Enumerated(EnumType.STRING)
    @Column(name = "confidentiality_level", nullable = false, length = 20)
    private OpportunityConfidentialityLevel confidentialityLevel =
            OpportunityConfidentialityLevel.STANDARD;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20)
    private OpportunityVisibility visibility =
            OpportunityVisibility.CAMPUS;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OpportunityStatus status =
            OpportunityStatus.DRAFT;

    // Administrative moderation is separate from the owner's recruitment lifecycle.
    @Enumerated(EnumType.STRING)
    @Column(name = "moderation_status", nullable = false, length = 20)
    private OpportunityModerationStatus moderationStatus = OpportunityModerationStatus.VISIBLE;

    @Column(name = "moderated_at")
    private Instant moderatedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "moderated_by_user_id")
    private User moderatedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    @OneToMany(
            mappedBy = "opportunity",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("displayOrder ASC, createdAt ASC")
    private List<OpportunityRole> roles = new ArrayList<>();

    @OneToMany(
            mappedBy = "opportunity",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("displayOrder ASC, createdAt ASC")
    private List<OpportunityFocusArea> focusAreas =
            new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;


    // Maintain both sides of the relationship.

    public void addRole(OpportunityRole role) {

        roles.add(role);
        role.setOpportunity(this);
    }

    public void addFocusArea(OpportunityFocusArea focusArea) {

        focusAreas.add(focusArea);
        focusArea.setOpportunity(this);
    }
}