package com.researchconnect.service.impl;

import com.researchconnect.enums.OtpChallengePurpose;
import com.researchconnect.service.OtpCryptographyService;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class OtpCryptographyServiceImpl
        implements OtpCryptographyService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SHA256_ALGORITHM = "SHA-256";

    private static final int OTP_BOUND = 1_000_000;
    private static final int CRYPTO_OUTPUT_LENGTH = 32;
    private static final int TOKEN_BYTES = 32;

    /*
     * Preserve the original signup OTP domain.
     * This is required to verify previously generated
     * signup OTP challenges.
     */
    private static final String SIGNUP_OTP_DOMAIN =
            "researchconnect:signup-otp:v1";

    /*
     * Separate domain for password-reset OTP.
     */
    private static final String PASSWORD_RESET_OTP_DOMAIN =
            "researchconnect:password-reset-otp:v1";

    /*
     * Separate digest domain for password-reset authorization tokens.
     */
    private static final String PASSWORD_RESET_TOKEN_DOMAIN =
            "researchconnect:password-reset-token:v1";

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private static final Pattern OTP_PATTERN =
            Pattern.compile("^[0-9]{6}$");

    private static final Pattern SIGNUP_TOKEN_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{43}$");

    private static final Pattern PASSWORD_RESET_TOKEN_PATTERN =
            Pattern.compile("^[A-Za-z0-9_-]{43}$");

    @Value("${researchconnect.security.otp.hmac-key:}")
    private String encodedHmacKey;

    private SecretKeySpec hmacKey;

    // ==========================================
    // INITIALIZE HMAC KEY
    // ==========================================

    @PostConstruct
    public void initializeHmacKey() {

        if (encodedHmacKey == null || encodedHmacKey.isBlank()) {
            throw new IllegalStateException(
                    "RESEARCHCONNECT_OTP_HMAC_KEY is not configured."
            );
        }

        final byte[] keyBytes;

        try {

            keyBytes = Base64.getDecoder()
                    .decode(encodedHmacKey.trim());

        } catch (IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "OTP HMAC key must be valid Base64.",
                    exception
            );
        }

        try {

            if (keyBytes.length < CRYPTO_OUTPUT_LENGTH) {
                throw new IllegalStateException(
                        "OTP HMAC key must contain at least 32 random bytes."
                );
            }

            hmacKey = new SecretKeySpec(
                    keyBytes,
                    HMAC_ALGORITHM
            );

        } finally {

            Arrays.fill(keyBytes, (byte) 0);

            encodedHmacKey = null;
        }
    }

    // ==========================================
    // 1. GENERATE OTP
    // ==========================================

    /*
     * Backward-compatible signup method.
     *
     * Existing callers continue to generate signup OTPs
     * using the original cryptographic domain.
     */

    @Override
    public GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType
    ) {

        return generateOtp(
                challengeId,
                email,
                accountType,
                OtpChallengePurpose.SIGNUP
        );
    }

    /*
     * Purpose-aware OTP generation.
     */

    @Override
    public GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType,
            OtpChallengePurpose purpose
    ) {

        Objects.requireNonNull(
                challengeId,
                "Challenge ID is required."
        );

        Objects.requireNonNull(
                purpose,
                "OTP challenge purpose is required."
        );

        String normalizedEmail = normalizeEmail(email);

        String normalizedAccountType =
                normalizeAccountType(accountType);

        int randomNumber = SECURE_RANDOM.nextInt(OTP_BOUND);

        String otp = String.format(
                Locale.ROOT,
                "%06d",
                randomNumber
        );

        byte[] verifier = calculateOtpVerifier(
                challengeId,
                normalizedEmail,
                normalizedAccountType,
                purpose,
                otp
        );

        return new GeneratedOtp(otp, verifier);
    }

    // ==========================================
    // 2. VERIFY OTP
    // ==========================================

    /*
     * Backward-compatible signup verification.
     */

    @Override
    public boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            String suppliedOtp,
            byte[] storedVerifier
    ) {

        return verifyOtp(
                challengeId,
                email,
                accountType,
                OtpChallengePurpose.SIGNUP,
                suppliedOtp,
                storedVerifier
        );
    }

    /*
     * Purpose-aware verification.
     */

    @Override
    public boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            OtpChallengePurpose purpose,
            String suppliedOtp,
            byte[] storedVerifier
    ) {

        Objects.requireNonNull(
                challengeId,
                "Challenge ID is required."
        );

        Objects.requireNonNull(
                purpose,
                "OTP challenge purpose is required."
        );

        if (storedVerifier == null
                || storedVerifier.length != CRYPTO_OUTPUT_LENGTH) {

            return false;
        }

        if (suppliedOtp == null
                || !OTP_PATTERN.matcher(suppliedOtp).matches()) {

            return false;
        }

        String normalizedEmail = normalizeEmail(email);

        String normalizedAccountType =
                normalizeAccountType(accountType);

        byte[] candidateVerifier = calculateOtpVerifier(
                challengeId,
                normalizedEmail,
                normalizedAccountType,
                purpose,
                suppliedOtp
        );

        return MessageDigest.isEqual(
                candidateVerifier,
                storedVerifier
        );
    }

    // ==========================================
    // 3. CALCULATE OTP HMAC VERIFIER
    // ==========================================

    private byte[] calculateOtpVerifier(
            UUID challengeId,
            String email,
            String accountType,
            OtpChallengePurpose purpose,
            String otp
    ) {

        String domain = switch (purpose) {

            case SIGNUP ->
                    SIGNUP_OTP_DOMAIN;

            case PASSWORD_RESET ->
                    PASSWORD_RESET_OTP_DOMAIN;
        };

        byte[] payload = createOtpPayload(
                domain,
                challengeId,
                email,
                accountType,
                otp
        );

        try {

            Mac mac = Mac.getInstance(HMAC_ALGORITHM);

            mac.init(hmacKey);

            return mac.doFinal(payload);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to calculate OTP verifier.",
                    exception
            );

        } finally {

            Arrays.fill(payload, (byte) 0);
        }
    }

    /*
     * Bind the OTP verifier to:
     *
     * - Cryptographic domain
     * - Challenge ID
     * - Normalized email
     * - Account type
     * - OTP
     *
     * Length-prefixed fields prevent ambiguous concatenation.
     */

    private static byte[] createOtpPayload(
            String domain,
            UUID challengeId,
            String email,
            String accountType,
            String otp
    ) {

        byte[][] fields = {

                domain.getBytes(StandardCharsets.UTF_8),

                challengeId.toString()
                        .getBytes(StandardCharsets.UTF_8),

                email.getBytes(StandardCharsets.UTF_8),

                accountType.getBytes(StandardCharsets.UTF_8),

                otp.getBytes(StandardCharsets.US_ASCII)
        };

        int totalLength = 0;

        for (byte[] field : fields) {

            totalLength += Integer.BYTES + field.length;
        }

        ByteBuffer buffer = ByteBuffer.allocate(totalLength);

        for (byte[] field : fields) {

            buffer.putInt(field.length);

            buffer.put(field);
        }

        return buffer.array();
    }

    // ==========================================
    // 4. GENERATE SIGNUP TOKEN
    // ==========================================

    @Override
    public GeneratedSignupToken generateSignupToken() {

        String rawToken = generateRawToken();

        byte[] digest = calculateSignupTokenDigest(rawToken);

        return new GeneratedSignupToken(
                rawToken,
                digest
        );
    }

    // ==========================================
    // 5. PUBLIC SIGNUP TOKEN DIGEST
    // ==========================================

    @Override
    public byte[] digestSignupToken(String rawToken) {

        if (rawToken == null
                || !SIGNUP_TOKEN_PATTERN.matcher(rawToken).matches()) {

            throw new IllegalArgumentException(
                    "Signup token format is invalid."
            );
        }

        return calculateSignupTokenDigest(rawToken);
    }

    // ==========================================
    // 6. VERIFY SIGNUP TOKEN
    // ==========================================

    @Override
    public boolean verifySignupToken(
            String suppliedToken,
            byte[] storedDigest
    ) {

        if (suppliedToken == null
                || !SIGNUP_TOKEN_PATTERN.matcher(suppliedToken).matches()) {

            return false;
        }

        if (storedDigest == null
                || storedDigest.length != CRYPTO_OUTPUT_LENGTH) {

            return false;
        }

        byte[] candidateDigest =
                calculateSignupTokenDigest(suppliedToken);

        return MessageDigest.isEqual(
                candidateDigest,
                storedDigest
        );
    }

    // ==========================================
    // 7. GENERATE PASSWORD RESET TOKEN
    // ==========================================

    @Override
    public GeneratedPasswordResetToken generatePasswordResetToken() {

        String rawToken = generateRawToken();

        byte[] digest =
                calculatePasswordResetTokenDigest(rawToken);

        return new GeneratedPasswordResetToken(
                rawToken,
                digest
        );
    }

    // ==========================================
    // 8. PUBLIC PASSWORD RESET TOKEN DIGEST
    // ==========================================

    @Override
    public byte[] digestPasswordResetToken(String rawToken) {

        if (rawToken == null
                || !PASSWORD_RESET_TOKEN_PATTERN
                .matcher(rawToken)
                .matches()) {

            throw new IllegalArgumentException(
                    "Password reset token format is invalid."
            );
        }

        return calculatePasswordResetTokenDigest(rawToken);
    }

    // ==========================================
    // 9. VERIFY PASSWORD RESET TOKEN
    // ==========================================

    @Override
    public boolean verifyPasswordResetToken(
            String suppliedToken,
            byte[] storedDigest
    ) {

        if (suppliedToken == null
                || !PASSWORD_RESET_TOKEN_PATTERN
                .matcher(suppliedToken)
                .matches()) {

            return false;
        }

        if (storedDigest == null
                || storedDigest.length != CRYPTO_OUTPUT_LENGTH) {

            return false;
        }

        byte[] candidateDigest =
                calculatePasswordResetTokenDigest(suppliedToken);

        return MessageDigest.isEqual(
                candidateDigest,
                storedDigest
        );
    }

    // ==========================================
    // 10. GENERATE HIGH-ENTROPY RAW TOKEN
    // ==========================================

    private String generateRawToken() {

        byte[] tokenBytes = new byte[TOKEN_BYTES];

        try {

            SECURE_RANDOM.nextBytes(tokenBytes);

            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(tokenBytes);

        } finally {

            Arrays.fill(tokenBytes, (byte) 0);
        }
    }

    // ==========================================
    // 11. CALCULATE SIGNUP TOKEN DIGEST
    // ==========================================

    /*
     * IMPORTANT:
     * Keep the original signup digest calculation unchanged.
     * Existing stored signup tokens must remain verifiable.
     */

    private static byte[] calculateSignupTokenDigest(
            String rawToken
    ) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(SHA256_ALGORITHM);

            return digest.digest(
                    rawToken.getBytes(StandardCharsets.US_ASCII)
            );

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to calculate signup token digest.",
                    exception
            );
        }
    }

    // ==========================================
    // 12. CALCULATE PASSWORD RESET TOKEN DIGEST
    // ==========================================

    /*
     * Password reset tokens use a separate domain.
     * This prevents cross-purpose digest reuse.
     */

    private static byte[] calculatePasswordResetTokenDigest(
            String rawToken
    ) {

        byte[] domainBytes =
                PASSWORD_RESET_TOKEN_DOMAIN
                        .getBytes(StandardCharsets.UTF_8);

        byte[] tokenBytes =
                rawToken.getBytes(StandardCharsets.US_ASCII);

        byte[] payload = ByteBuffer.allocate(
                        Integer.BYTES
                                + domainBytes.length
                                + Integer.BYTES
                                + tokenBytes.length
                )
                .putInt(domainBytes.length)
                .put(domainBytes)
                .putInt(tokenBytes.length)
                .put(tokenBytes)
                .array();

        try {

            MessageDigest digest =
                    MessageDigest.getInstance(SHA256_ALGORITHM);

            return digest.digest(payload);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to calculate password reset token digest.",
                    exception
            );

        } finally {

            Arrays.fill(payload, (byte) 0);
            Arrays.fill(domainBytes, (byte) 0);
            Arrays.fill(tokenBytes, (byte) 0);
        }
    }

    // ==========================================
    // 13. INPUT NORMALIZATION
    // ==========================================

    private static String normalizeEmail(String email) {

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
                    "Email format is invalid."
            );
        }

        return normalized;
    }

    private static String normalizeAccountType(
            String accountType
    ) {

        if (accountType == null || accountType.isBlank()) {

            throw new IllegalArgumentException(
                    "Account type is required."
            );
        }

        String normalized = accountType.trim()
                .toUpperCase(Locale.ROOT);

        if (!normalized.equals("STUDENT")
                && !normalized.equals("FACULTY")) {

            throw new IllegalArgumentException(
                    "Unsupported account type."
            );
        }

        return normalized;
    }
}