
package com.researchconnect.service.impl;

import com.researchconnect.repository.RateLimitBucketRepository;
import com.researchconnect.service.RateLimitCleanupService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class RateLimitCleanupServiceImpl
        implements RateLimitCleanupService {

    // ==========================================
    // DEPENDENCY INJECTION
    // ==========================================

    @Autowired
    private RateLimitBucketRepository rateLimitBucketRepository;

    @Autowired
    private Clock clock;

    // ==========================================
    // MANUAL CLEANUP
    // ==========================================

    @Override
    @Transactional
    public int deleteExpiredBuckets() {

        Instant cutoff = clock.instant();

        return rateLimitBucketRepository.deleteExpiredBuckets(
                cutoff
        );
    }

    // ==========================================
    // SCHEDULED CLEANUP
    // ==========================================

    @Scheduled(
            fixedDelayString =
                    "${researchgate.security.rate-limit.cleanup-interval:PT1H}",
            initialDelayString =
                    "${researchgate.security.rate-limit.cleanup-initial-delay:PT1H}"
    )
    @Transactional
    public void scheduledCleanup() {

        Instant cutoff = clock.instant();

        rateLimitBucketRepository.deleteExpiredBuckets(
                cutoff
        );
    }
}
