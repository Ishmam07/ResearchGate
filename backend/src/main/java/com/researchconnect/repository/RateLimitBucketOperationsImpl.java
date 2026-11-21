package com.researchconnect.repository;

import com.researchconnect.enums.RateLimitBucketType;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class RateLimitBucketOperationsImpl
        implements RateLimitBucketOperations {

    @Autowired
    private NamedParameterJdbcTemplate jdbcTemplate;

    // ==========================================
    // ATOMICALLY INCREMENT AND RETURN COUNT
    // ==========================================

    @Override
    public int incrementAndGetCount(
            RateLimitBucketType bucketType,
            byte[] subjectDigest,
            Instant windowStartedAt,
            Instant windowEndsAt
    ) {

        if (bucketType == null
                || subjectDigest == null
                || subjectDigest.length != 32
                || windowStartedAt == null
                || windowEndsAt == null
                || !windowEndsAt.isAfter(windowStartedAt)) {

            throw new IllegalArgumentException(
                    "Invalid rate-limit bucket parameters."
            );
        }

        String sql = """
                INSERT INTO rate_limit_buckets (
                    bucket_type,
                    subject_digest,
                    window_started_at,
                    window_ends_at,
                    request_count,
                    created_at,
                    updated_at
                )
                VALUES (
                    :bucketType,
                    :subjectDigest,
                    :windowStartedAt,
                    :windowEndsAt,
                    1,
                    CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP
                )
                ON CONFLICT (
                    bucket_type,
                    subject_digest,
                    window_started_at
                )
                DO UPDATE SET
                    request_count =
                        rate_limit_buckets.request_count + 1,
                    updated_at = CURRENT_TIMESTAMP
                RETURNING request_count
                """;

        MapSqlParameterSource parameters =
                new MapSqlParameterSource();

        parameters.addValue(
                "bucketType",
                bucketType.name()
        );

        parameters.addValue(
                "subjectDigest",
                subjectDigest
        );

        parameters.addValue(
                "windowStartedAt",
                Timestamp.from(windowStartedAt)
        );

        parameters.addValue(
                "windowEndsAt",
                Timestamp.from(windowEndsAt)
        );

        Integer updatedCount = jdbcTemplate.queryForObject(
                sql,
                parameters,
                Integer.class
        );

        if (updatedCount == null) {
            throw new IllegalStateException(
                    "Rate-limit counter update returned no result."
            );
        }

        return updatedCount;
    }
}