
package com.researchconnect.service;

import com.researchconnect.enums.RateLimitBucketType;

public interface RateLimitDigestService {

    byte[] createDigest(
            RateLimitBucketType bucketType,
            String subject
    );
}
