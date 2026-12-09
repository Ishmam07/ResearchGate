package com.researchconnect.entity;

import com.researchconnect.enums.ProjectWorkingAgreementStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_working_agreements") @Getter @Setter @NoArgsConstructor
public class ResearchProjectWorkingAgreement {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="created_by_user_id", nullable=false, updatable=false) private User createdBy;
    @Column(name="version_number", nullable=false, updatable=false) private int versionNumber;
    @Column(nullable=false, length=180) private String title;
    @Column(nullable=false, columnDefinition="text") private String content;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=16) private ProjectWorkingAgreementStatus status=ProjectWorkingAgreementStatus.DRAFT;
    @Column(name="published_at") private Instant publishedAt;
    @Version @Column(nullable=false) private long version;
    @CreationTimestamp @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
    @UpdateTimestamp @Column(name="updated_at", nullable=false) private Instant updatedAt;
}
