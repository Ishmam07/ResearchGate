
package com.researchconnect.repository;

import com.researchconnect.entity.RateLimitBucket;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface RateLimitBucketRepository
        extends JpaRepository<RateLimitBucket, UUID>,
        RateLimitBucketOperations {

    // ==========================================
    // DELETE EXPIRED RATE-LIMIT BUCKETS
    // ==========================================

    @Modifying
    @Query("""
        DELETE FROM RateLimitBucket bucket
        WHERE bucket.windowEndsAt < :cutoff
        """)
    int deleteExpiredBuckets(
            @Param("cutoff") Instant cutoff
    );

    /** Removes all rate-limit windows for one keyed subject digest. */
    @Modifying
    @Query("""
            DELETE FROM RateLimitBucket bucket
            WHERE bucket.bucketType = :bucketType
              AND bucket.subjectDigest = :subjectDigest
            """)
    int deleteByBucketTypeAndSubjectDigest(
            @Param("bucketType") com.researchconnect.enums.RateLimitBucketType bucketType,
            @Param("subjectDigest") byte[] subjectDigest
    );
}
