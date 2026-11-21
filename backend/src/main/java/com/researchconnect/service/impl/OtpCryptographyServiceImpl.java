
package com.researchconnect.service.impl;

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
    private static final int SIGNUP_TOKEN_BYTES = 32;

    /*
     * Internal cryptographic domain identifier.
     * Keep stable to preserve verification of existing challenges.
     */
    private static final String OTP_DOMAIN =
            "researchconnect:signup-otp:v1";

    private static final SecureRandom SECURE_RANDOM =
            new SecureRandom();

    private static final Pattern OTP_PATTERN =
            Pattern.compile("^[0-9]{6}$");

    private static final Pattern SIGNUP_TOKEN_PATTERN =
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

    @Override
    public GeneratedOtp generateOtp(
            UUID challengeId,
            String email,
            String accountType
    ) {

        Objects.requireNonNull(
                challengeId,
                "Challenge ID is required."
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
                otp
        );

        return new GeneratedOtp(otp, verifier);
    }

    // ==========================================
    // 2. VERIFY OTP
    // ==========================================

    @Override
    public boolean verifyOtp(
            UUID challengeId,
            String email,
            String accountType,
            String suppliedOtp,
            byte[] storedVerifier
    ) {

        Objects.requireNonNull(
                challengeId,
                "Challenge ID is required."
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
            String otp
    ) {

        byte[] payload = createOtpPayload(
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
     * - Challenge ID
     * - Normalized email
     * - Account type
     * - OTP
     *
     * Length-prefixed fields prevent ambiguous concatenation.
     */

    private static byte[] createOtpPayload(
            UUID challengeId,
            String email,
            String accountType,
            String otp
    ) {

        byte[][] fields = {
                OTP_DOMAIN.getBytes(StandardCharsets.UTF_8),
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

        byte[] tokenBytes = new byte[SIGNUP_TOKEN_BYTES];

        SECURE_RANDOM.nextBytes(tokenBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        Arrays.fill(tokenBytes, (byte) 0);

        byte[] digest = calculateSignupTokenDigest(rawToken);

        return new GeneratedSignupToken(rawToken, digest);
    }

    // ==========================================
    // 5. VERIFY SIGNUP TOKEN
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
    // 6. CALCULATE SIGNUP TOKEN DIGEST
    // ==========================================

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
    // 7. INPUT NORMALIZATION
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
