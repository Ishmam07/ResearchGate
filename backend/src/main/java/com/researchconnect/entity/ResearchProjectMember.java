package com.researchconnect.entity;

import com.researchconnect.enums.ResearchProjectMembershipStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "research_project_members")
@Getter
@Setter
@NoArgsConstructor
public class ResearchProjectMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false, updatable = false)
    private ResearchProject project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_user_id", nullable = false, updatable = false)
    private User member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_affiliation_id", nullable = false, updatable = false)
    private Affiliation memberAffiliation;

    // Exactly one origin is present: a direct Project invitation or an
    // accepted role-specific Opportunity invitation for a linked campaign.
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invitation_id", updatable = false, unique = true)
    private ResearchProjectInvitation invitation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opportunity_id", updatable = false)
    private ResearchOpportunity opportunity;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "opportunity_invitation_id", updatable = false, unique = true)
    private OpportunityInvitation opportunityInvitation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ResearchProjectMembershipStatus status = ResearchProjectMembershipStatus.ACTIVE;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "removed_at")
    private Instant removedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
