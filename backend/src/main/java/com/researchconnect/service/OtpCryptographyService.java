
package com.researchconnect.service;

import java.util.Objects;
import java.util.UUID;

public interface OtpCryptographyService {

    // Generate a 6-digit OTP and its HMAC verifier.
    GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType
    );

    // Verify the supplied OTP against its stored HMAC verifier.
    boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            String suppliedOtp,
            byte[] storedVerifier
    );

    // Generate a high-entropy, single-use signup token.
    GeneratedSignupToken generateSignupToken();

    // Verify a raw signup token against its stored digest.
    boolean verifySignupToken(
            String suppliedToken,
            byte[] storedDigest
    );

    /*
     * Internal service result.
     * Defensive copies prevent callers from changing the byte arrays.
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
     * Raw token is returned only when it is generated.
     * Only its digest should be persisted.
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
}
