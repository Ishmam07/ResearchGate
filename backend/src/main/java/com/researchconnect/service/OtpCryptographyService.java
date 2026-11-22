package com.researchconnect.service;

import com.researchconnect.enums.OtpChallengePurpose;

import java.util.Objects;
import java.util.UUID;

public interface OtpCryptographyService {

    // ==========================================
    // OTP GENERATION AND VERIFICATION
    // ==========================================

    // Existing signup-compatible method.
    GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType
    );

    boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            String suppliedOtp,
            byte[] storedVerifier
    );

    // Purpose-aware methods for new OTP challenges.
    GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType,
            OtpChallengePurpose purpose
    );

    boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            OtpChallengePurpose purpose,
            String suppliedOtp,
            byte[] storedVerifier
    );

    // ==========================================
    // SIGNUP TOKEN
    // ==========================================

    GeneratedSignupToken generateSignupToken();

    byte[] digestSignupToken(String rawToken);

    boolean verifySignupToken(
            String suppliedToken,
            byte[] storedDigest
    );

    // ==========================================
    // PASSWORD RESET TOKEN
    // ==========================================

    GeneratedPasswordResetToken generatePasswordResetToken();

    byte[] digestPasswordResetToken(String rawToken);

    boolean verifyPasswordResetToken(
            String suppliedToken,
            byte[] storedDigest
    );

    /*
     * OTP result.
     * Defensive copies prevent callers from changing byte arrays.
     */
    record GeneratedOtp(
            String value,
            byte[] verifier
    ) {
        public GeneratedOtp {
            Objects.requireNonNull(value, "OTP value is required");
            Objects.requireNonNull(verifier, "OTP verifier is required");

            if (verifier.length != 32) {
                throw new IllegalArgumentException(
                        "OTP verifier must contain exactly 32 bytes."
                );
            }

            verifier = verifier.clone();
        }

        public byte[] verifier() {
            return verifier.clone();
        }
    }

    /*
     * Signup authorization token.
     */
    record GeneratedSignupToken(
            String rawToken,
            byte[] digest
    ) {
        public GeneratedSignupToken {
            Objects.requireNonNull(rawToken, "Raw token is required");
            Objects.requireNonNull(digest, "Token digest is required");

            if (digest.length != 32) {
                throw new IllegalArgumentException(
                        "Signup token digest must contain exactly 32 bytes."
                );
            }

            digest = digest.clone();
        }

        public byte[] digest() {
            return digest.clone();
        }
    }

    /*
     * Password-reset authorization token.
     * Kept separate from signup authorization tokens.
     */
    record GeneratedPasswordResetToken(
            String rawToken,
            byte[] digest
    ) {
        public GeneratedPasswordResetToken {
            Objects.requireNonNull(rawToken, "Raw token is required");
            Objects.requireNonNull(digest, "Token digest is required");

            if (digest.length != 32) {
                throw new IllegalArgumentException(
                        "Password reset token digest must contain exactly 32 bytes."
                );
            }

            digest = digest.clone();
        }

        public byte[] digest() {
            return digest.clone();
        }
    }
}