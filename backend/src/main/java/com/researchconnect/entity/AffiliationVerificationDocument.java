package com.researchconnect.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "verification_documents")
@Getter
@Setter
@NoArgsConstructor
public class AffiliationVerificationDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // One verification request accepts one document record.

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "verification_record_id",
            nullable = false,
            unique = true
    )
    private VerificationRecord verificationRecord;

    // Random server-generated storage identifier.

    @Column(
            name = "storage_key",
            nullable = false,
            unique = true,
            updatable = false
    )
    private UUID storageKey;

    @Column(name = "content_type", nullable = false, length = 32)
    private String contentType;

    @Column(name = "file_size_bytes", nullable = false)
    private long fileSizeBytes;

    // Default String mapping uses VARCHAR(64).

    @Column(
            name = "sha256_hex",
            nullable = false,
            length = 64
    )
    private String sha256Hex;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "uploaded_by_user_id", nullable = false)
    private User uploadedBy;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private Instant uploadedAt;

    // Metadata may be retained after physical image deletion.

    @Column(name = "deleted_at")
    private Instant deletedAt;

    // Failed physical deletion attempts are retried after a backoff period.

    @Column(name = "deletion_attempted_at")
    private Instant deletionAttemptedAt;
}
