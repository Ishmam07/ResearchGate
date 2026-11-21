
package com.researchconnect.service;

import com.researchconnect.enums.RateLimitBucketType;

import java.time.Instant;

public interface RateLimitService {

    RateLimitResult consume(
            RateLimitBucketType bucketType,
            String subject
    );

    record RateLimitResult(
            boolean allowed,
            int remainingRequests,
            Instant windowEndsAt
    ) {
    }
}
