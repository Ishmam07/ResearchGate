
package com.researchconnect.service.impl;

import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.service.RateLimitDigestService;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;

@Service
public class RateLimitDigestServiceImpl
        implements RateLimitDigestService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private static final int KEY_MIN_LENGTH = 32;

    private static final String DIGEST_DOMAIN =
            "researchgate:rate-limit:v1";

    @Value("${researchgate.security.rate-limit.hmac-key:}")
    private String encodedHmacKey;

    private SecretKeySpec hmacKey;

    // ==========================================
    // INITIALIZE HMAC KEY
    // ==========================================

    @PostConstruct
    public void initializeHmacKey() {

        if (encodedHmacKey == null || encodedHmacKey.isBlank()) {
            throw new IllegalStateException(
                    "RESEARCHGATE_RATE_LIMIT_HMAC_KEY is not configured."
            );
        }

        final byte[] keyBytes;

        try {

            keyBytes = Base64.getDecoder()
                    .decode(encodedHmacKey.trim());

        } catch (IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "Rate-limit HMAC key must be valid Base64.",
                    exception
            );
        }

        try {

            if (keyBytes.length < KEY_MIN_LENGTH) {
                throw new IllegalStateException(
                        "Rate-limit HMAC key must contain at least 32 random bytes."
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
    // CREATE SUBJECT DIGEST
    // ==========================================

    @Override
    public byte[] createDigest(
            RateLimitBucketType bucketType,
            String subject
    ) {

        if (bucketType == null) {
            throw new IllegalArgumentException(
                    "Rate-limit bucket type is required."
            );
        }

        String normalizedSubject =
                normalizeSubject(bucketType, subject);

        byte[] payload = createPayload(
                bucketType,
                normalizedSubject
        );

        try {

            Mac mac = Mac.getInstance(HMAC_ALGORITHM);

            mac.init(hmacKey);

            return mac.doFinal(payload);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Unable to generate rate-limit digest.",
                    exception
            );

        } finally {

            Arrays.fill(payload, (byte) 0);
        }
    }

    // ==========================================
    // NORMALIZE SUBJECT
    // ==========================================

    private String normalizeSubject(
            RateLimitBucketType bucketType,
            String subject
    ) {

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException(
                    "Rate-limit subject is required."
            );
        }

        String value = subject.trim();

        if (value.length() > 320
                || value.chars()
                .anyMatch(Character::isISOControl)) {

            throw new IllegalArgumentException(
                    "Rate-limit subject is invalid."
            );
        }

        return switch (bucketType) {

            case OTP_REQUEST_EMAIL,
                 OTP_VERIFY_EMAIL -> normalizeEmail(value);

            case OTP_REQUEST_IP,
                 OTP_VERIFY_IP -> normalizeIpAddress(value);

            case OTP_VERIFY_CHALLENGE -> normalizeChallengeId(value);

            case AFFIL_DOC_UPLOAD_USER_HOURLY,
                 AFFIL_DOC_UPLOAD_USER_DAILY -> normalizeUserId(value);
        };
    }

    // ==========================================
    // NORMALIZE EMAIL
    // ==========================================

    private String normalizeEmail(String email) {

        String normalized = email.toLowerCase(Locale.ROOT);

        if (!normalized.matches("^[^\\s@]+@[^\\s@]+$")) {
            throw new IllegalArgumentException(
                    "Invalid email rate-limit subject."
            );
        }

        return normalized;
    }

    // ==========================================
    // NORMALIZE IP ADDRESS
    // ==========================================

    private String normalizeIpAddress(String address) {

        try {

            // IPv6 address
            if (address.contains(":")) {

                if (!address.matches("[0-9a-fA-F:.]+")) {
                    throw new IllegalArgumentException(
                            "Invalid IP address."
                    );
                }

                InetAddress parsedAddress =
                        InetAddress.getByName(address);

                if (!(parsedAddress instanceof Inet6Address)) {
                    throw new IllegalArgumentException(
                            "Invalid IPv6 address."
                    );
                }

                return parsedAddress.getHostAddress()
                        .toLowerCase(Locale.ROOT);
            }

            // Strict IPv4 address
            String[] octets = address.split("\\.", -1);

            if (octets.length != 4) {
                throw new IllegalArgumentException(
                        "Invalid IPv4 address."
                );
            }

            StringBuilder normalized = new StringBuilder();

            for (int i = 0; i < octets.length; i++) {

                if (!octets[i].matches("[0-9]{1,3}")) {
                    throw new IllegalArgumentException(
                            "Invalid IPv4 address."
                    );
                }

                int value = Integer.parseInt(octets[i]);

                if (value > 255) {
                    throw new IllegalArgumentException(
                            "Invalid IPv4 address."
                    );
                }

                if (i > 0) {
                    normalized.append('.');
                }

                normalized.append(value);
            }

            return normalized.toString();

        } catch (IOException exception) {

            throw new IllegalArgumentException(
                    "Invalid IP address.",
                    exception
            );
        }
    }

    // ==========================================
    // NORMALIZE CHALLENGE UUID
    // ==========================================

    private String normalizeChallengeId(String challengeId) {

        try {

            UUID uuid = UUID.fromString(challengeId);

            if (!uuid.toString().equalsIgnoreCase(challengeId)) {
                throw new IllegalArgumentException(
                        "Invalid challenge identifier."
                );
            }

            return uuid.toString();

        } catch (IllegalArgumentException exception) {

            throw new IllegalArgumentException(
                    "Invalid challenge identifier.",
                    exception
            );
        }
    }

    // ==========================================
    // NORMALIZE AUTHENTICATED USER UUID
    // ==========================================

    private String normalizeUserId(String userId) {

        try {

            UUID uuid = UUID.fromString(userId);

            if (!uuid.toString().equalsIgnoreCase(userId)) {
                throw new IllegalArgumentException(
                        "Invalid user rate-limit subject."
                );
            }

            return uuid.toString();

        } catch (IllegalArgumentException exception) {

            throw new IllegalArgumentException(
                    "Invalid user rate-limit subject.",
                    exception
            );
        }
    }

    // ==========================================
    // BUILD HMAC PAYLOAD
    // ==========================================

    private byte[] createPayload(
            RateLimitBucketType bucketType,
            String normalizedSubject
    ) {

        byte[][] fields = {
                DIGEST_DOMAIN.getBytes(StandardCharsets.UTF_8),
                bucketType.name().getBytes(StandardCharsets.UTF_8),
                normalizedSubject.getBytes(StandardCharsets.UTF_8)
        };

        try {

            ByteArrayOutputStream output =
                    new ByteArrayOutputStream();

            try (DataOutputStream data =
                         new DataOutputStream(output)) {

                for (byte[] field : fields) {

                    data.writeInt(field.length);
                    data.write(field);
                }
            }

            return output.toByteArray();

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to create rate-limit digest payload.",
                    exception
            );

        } finally {

            for (byte[] field : fields) {
                Arrays.fill(field, (byte) 0);
            }
        }
    }
}
