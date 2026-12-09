package com.researchconnect.entity;

import com.researchconnect.enums.ProjectAgreementAcknowledgementEventType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="research_project_agreement_acknowledgement_events") @Getter @Setter @NoArgsConstructor
public class ResearchProjectAgreementAcknowledgementEvent {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="agreement_id", nullable=false, updatable=false) private ResearchProjectWorkingAgreement agreement;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="project_id", nullable=false, updatable=false) private ResearchProject project;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="member_user_id", nullable=false, updatable=false) private User member;
    @Enumerated(EnumType.STRING) @Column(name="event_type", nullable=false, length=24, updatable=false) private ProjectAgreementAcknowledgementEventType eventType;
    @Column(columnDefinition="text", updatable=false) private String comment;
    @Column(name="created_at", nullable=false, updatable=false) private Instant createdAt;
}
