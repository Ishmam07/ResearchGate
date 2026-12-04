
package com.researchconnect.entity;

import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "research_projects")
@Getter
@Setter
@NoArgsConstructor
public class ResearchProject {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Project owner.
    // Ownership cannot be changed after creation in Phase 7.

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "owner_user_id",
            nullable = false,
            updatable = false
    )
    private User owner;

    // Exact affiliation selected by the project owner.
    // PostgreSQL composite FK guarantees ownership consistency.

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "owner_affiliation_id",
            nullable = false,
            updatable = false
    )
    private Affiliation ownerAffiliation;

    // Optional originating opportunity.
    // A standalone project does not need an opportunity.

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "source_opportunity_id",
            updatable = false
    )
    private ResearchOpportunity sourceOpportunity;

    @Column(name = "title", nullable = false, length = 180)
    private String title;

    @Column(name = "research_goal", columnDefinition = "text")
    private String researchGoal;

    @Column(name = "research_area", length = 150)
    private String researchArea;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_stage", nullable = false, length = 30)
    private ResearchProjectStage projectStage =
            ResearchProjectStage.IDEA;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ResearchProjectStatus status =
            ResearchProjectStatus.DRAFT;

    @Column(name = "target_start_date")
    private LocalDate targetStartDate;

    @Column(name = "target_end_date")
    private LocalDate targetEndDate;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    // Owner-managed milestones.
    // Team task assignment is deferred to Phase 8.

    @OneToMany(
            mappedBy = "project",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("displayOrder ASC, createdAt ASC")
    private List<ResearchProjectMilestone> milestones =
            new ArrayList<>();

    // Recruitment campaigns linked to this private project. Opportunity
    // records are retained independently; deleting a project is not part
    // of the Phase 7 lifecycle.
    @OneToMany(mappedBy = "researchProject", fetch = FetchType.LAZY)
    @OrderBy("createdAt DESC")
    private List<ResearchOpportunity> recruitmentOpportunities =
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

    // Maintain both sides of the milestone relationship.

    public void addMilestone(ResearchProjectMilestone milestone) {

        if (milestone == null) {
            throw new IllegalArgumentException(
                    "Project milestone cannot be null."
            );
        }

        milestones.add(milestone);
        milestone.setProject(this);
    }

    // Maintain both sides of the recruitment relationship. An Opportunity
    // converted into a Project remains linked as the Project's first campaign.
    public void addRecruitmentOpportunity(ResearchOpportunity opportunity) {

        if (opportunity == null) {
            throw new IllegalArgumentException(
                    "Recruitment opportunity cannot be null."
            );
        }

        if (!recruitmentOpportunities.contains(opportunity)) {
            recruitmentOpportunities.add(opportunity);
        }
        opportunity.setResearchProject(this);
    }
}
