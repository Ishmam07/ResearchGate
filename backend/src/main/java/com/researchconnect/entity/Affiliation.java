
package com.researchconnect.entity;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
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
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "affiliations")
@Getter
@Setter
@NoArgsConstructor
public class Affiliation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "institution_code", nullable = false, length = 30)
    private String institutionCode;

    @Column(name = "institution_name", nullable = false, length = 150)
    private String institutionName;

    @Column(name = "department_name", length = 150)
    private String departmentName;

    @Column(name = "program_name", length = 150)
    private String programName;

    @Enumerated(EnumType.STRING)
    @Column(name = "affiliation_type", nullable = false, length = 20)
    private AffiliationType affiliationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private AffiliationVerificationStatus verificationStatus;

    @Column(name = "is_current", nullable = false)
    private boolean isCurrent;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verification_document_attempts", nullable = false)
    private int verificationDocumentAttempts;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    @Column(name = "submitted_at", nullable = false, updatable = false)
    private Instant submittedAt;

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
