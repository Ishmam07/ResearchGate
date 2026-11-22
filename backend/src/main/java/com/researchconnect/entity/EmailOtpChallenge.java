package com.researchconnect.entity;

import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.OtpChallengeStatus;
import com.researchconnect.enums.OtpChallengePurpose;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "email_otp_challenges")
@Getter
@Setter
@NoArgsConstructor
public class EmailOtpChallenge {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Setter(AccessLevel.NONE)
    @Column(name = "email", nullable = false, length = 320)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 20)
    private AccountType accountType;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 30)
    private OtpChallengePurpose purpose;

    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    @Column(
            name = "otp_verifier",
            nullable = false,
            columnDefinition = "bytea"
    )
    private byte[] otpVerifier;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OtpChallengeStatus status;

    @Getter
    @Setter(AccessLevel.NONE)
    @Column(name = "failed_attempts", nullable = false)
    private short failedAttempts;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "resend_available_at", nullable = false)
    private Instant resendAvailableAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public void setEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email is required."
            );
        }

        String normalized = email.trim()
                .toLowerCase(Locale.ROOT);

        if (normalized.length() > 320
                || normalized.chars()
                .anyMatch(Character::isISOControl)) {

            throw new IllegalArgumentException(
                    "Email is invalid."
            );
        }

        this.email = normalized;
    }

    public byte[] getOtpVerifier() {

        return otpVerifier == null
                ? null
                : otpVerifier.clone();
    }

    public void setOtpVerifier(byte[] otpVerifier) {

        Objects.requireNonNull(
                otpVerifier,
                "OTP verifier is required."
        );

        if (otpVerifier.length != 32) {
            throw new IllegalArgumentException(
                    "OTP verifier must contain exactly 32 bytes."
            );
        }

        this.otpVerifier = otpVerifier.clone();
    }

    public void setFailedAttempts(short failedAttempts) {

        if (failedAttempts < 0) {
            throw new IllegalArgumentException(
                    "Failed attempts cannot be negative."
            );
        }

        this.failedAttempts = failedAttempts;
    }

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