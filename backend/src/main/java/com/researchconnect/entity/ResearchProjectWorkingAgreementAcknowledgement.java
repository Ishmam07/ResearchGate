package com.researchconnect.entity;

import com.researchconnect.enums.ProjectAgreementAcknowledgementStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_working_agreement_acknowledgements") @Getter @Setter @NoArgsConstructor
public class ResearchProjectWorkingAgreementAcknowledgement {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="agreement_id", nullable=false, updatable=false) private ResearchProjectWorkingAgreement agreement;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="member_user_id", nullable=false, updatable=false) private User member;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=20) private ProjectAgreementAcknowledgementStatus status;
    @Column(name="comment", length=1500) private String comment;
    @Column(name="acted_at", nullable=false) private Instant actedAt;
    @Version @Column(nullable=false) private long version;
}
