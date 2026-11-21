
package com.researchconnect.service;

public interface RateLimitCleanupService {

    int deleteExpiredBuckets();
}
