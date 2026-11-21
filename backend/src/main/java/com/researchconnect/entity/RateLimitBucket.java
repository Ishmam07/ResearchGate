
package com.researchconnect.entity;

import com.researchconnect.enums.RateLimitBucketType;
import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "rate_limit_buckets",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_rate_limit_buckets_subject_window",
                        columnNames = {
                                "bucket_type",
                                "subject_digest",
                                "window_started_at"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_rate_limit_buckets_window_ends_at",
                        columnList = "window_ends_at"
                ),
                @Index(
                        name = "idx_rate_limit_buckets_type_window",
                        columnList = "bucket_type, window_ends_at"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class RateLimitBucket {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "bucket_type", nullable = false, length = 40)
    private RateLimitBucketType bucketType;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(
            name = "subject_digest",
            nullable = false,
            columnDefinition = "bytea"
    )
    private byte[] subjectDigest;

    @Column(name = "window_started_at", nullable = false)
    private Instant windowStartedAt;

    @Column(name = "window_ends_at", nullable = false)
    private Instant windowEndsAt;

    @Column(name = "request_count", nullable = false)
    private int requestCount = 1;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // ==========================================
    // DEFENSIVE COPY FOR SUBJECT DIGEST
    // ==========================================

    public byte[] getSubjectDigest() {

        return subjectDigest == null
                ? null
                : subjectDigest.clone();
    }

    public void setSubjectDigest(byte[] subjectDigest) {

        Objects.requireNonNull(
                subjectDigest,
                "Subject digest is required."
        );

        if (subjectDigest.length != 32) {
            throw new IllegalArgumentException(
                    "Subject digest must contain exactly 32 bytes."
            );
        }

        this.subjectDigest = subjectDigest.clone();
    }

    // ==========================================
    // JPA TIMESTAMP CALLBACKS
    // ==========================================

    @PrePersist
    protected void onCreate() {

        Instant now = Instant.now();

        if (createdAt == null) {
            createdAt = now;
        }

        if (updatedAt == null) {
            updatedAt = createdAt;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
