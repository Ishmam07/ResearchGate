
package com.researchconnect.repository;

import com.researchconnect.enums.RateLimitBucketType;

import java.time.Instant;

public interface RateLimitBucketOperations {

    int incrementAndGetCount(
            RateLimitBucketType bucketType,
            byte[] subjectDigest,
            Instant windowStartedAt,
            Instant windowEndsAt
    );
}
