package com.researchconnect.entity;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "password_reset_tokens",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_password_reset_tokens_challenge",
                        columnNames = "challenge_id"
                ),
                @UniqueConstraint(
                        name = "uq_password_reset_tokens_digest",
                        columnNames = "token_digest"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@Access(AccessType.FIELD)
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "challenge_id",
            nullable = false,
            unique = true
    )
    private EmailOtpChallenge challenge;

    @Column(
            name = "token_digest",
            nullable = false,
            unique = true,
            columnDefinition = "bytea"
    )
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private byte[] tokenDigest;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public byte[] getTokenDigest() {
        return tokenDigest == null
                ? null
                : tokenDigest.clone();
    }

    public void setTokenDigest(byte[] tokenDigest) {
        if (tokenDigest == null || tokenDigest.length != 32) {
            throw new IllegalArgumentException(
                    "Password reset token digest must contain exactly 32 bytes."
            );
        }

        this.tokenDigest = tokenDigest.clone();
    }

    @PrePersist
    protected void onCreate() {
        if (issuedAt == null) {
            issuedAt = Instant.now();
        }
    }
}