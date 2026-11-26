package com.researchconnect.service.impl;

import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import com.researchconnect.service.PrivateVerificationDocumentRetentionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Removes private image bytes 30 days after a final Admin decision by default.
 * The verification document metadata and review history remain in PostgreSQL.
 */
@Service
public class PrivateVerificationDocumentRetentionServiceImpl
        implements PrivateVerificationDocumentRetentionService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    PrivateVerificationDocumentRetentionServiceImpl.class
            );

    private final AffiliationVerificationDocumentRepository documentRepository;

    private final PrivateVerificationDocumentStorageService storageService;

    private final Clock clock;

    private final long reviewedDocumentRetentionDays;

    private final int batchSize;

    private final long deletionRetryBackoffHours;

    private final boolean enabled;

    public PrivateVerificationDocumentRetentionServiceImpl(
            AffiliationVerificationDocumentRepository documentRepository,
            PrivateVerificationDocumentStorageService storageService,
            Clock clock,
            @Value("${researchconnect.storage.retention.reviewed-document-days:30}")
            long reviewedDocumentRetentionDays,
            @Value("${researchconnect.storage.retention.batch-size:100}")
            int batchSize,
            @Value("${researchconnect.storage.retention.deletion-retry-backoff-hours:6}")
            long deletionRetryBackoffHours,
            @Value("${researchconnect.storage.retention.enabled:true}")
            boolean enabled
    ) {
        this.documentRepository = documentRepository;
        this.storageService = storageService;
        this.clock = clock;
        this.reviewedDocumentRetentionDays = reviewedDocumentRetentionDays;
        this.batchSize = batchSize;
        this.deletionRetryBackoffHours = deletionRetryBackoffHours;
        this.enabled = enabled;

        if (reviewedDocumentRetentionDays < 1) {
            throw new IllegalArgumentException(
                    "Reviewed document retention must be at least one day."
            );
        }

        if (batchSize < 1 || batchSize > 1000) {
            throw new IllegalArgumentException(
                    "Document retention batch size must be between 1 and 1000."
            );
        }

        if (deletionRetryBackoffHours < 1) {
            throw new IllegalArgumentException(
                    "Document deletion retry backoff must be at least one hour."
            );
        }
    }

    /**
     * Scheduled cleanup is deliberately bounded so a large backlog does not
     * hold a long-running transaction or monopolize application resources.
     * Another cycle processes the next batch.
     */
    @Override
    @Transactional
    public int deleteExpiredReviewedDocuments() {
        return performCleanup();
    }

    @Scheduled(
            fixedDelayString =
                    "${researchconnect.storage.retention.cleanup-interval:PT1H}",
            initialDelayString =
                    "${researchconnect.storage.retention.cleanup-initial-delay:PT5M}"
    )
    @Transactional
    public void scheduledCleanup() {
        performCleanup();
    }

    private int performCleanup() {

        if (!enabled) {
            return 0;
        }

        Instant now = clock.instant();
        Instant cutoff = now.minus(
                Duration.ofDays(reviewedDocumentRetentionDays)
        );

        Instant retryBefore = now.minus(
                Duration.ofHours(deletionRetryBackoffHours)
        );

        List<AffiliationVerificationDocument> dueDocuments =
                documentRepository.findReviewedDocumentsDueForDeletion(
                        cutoff,
                        retryBefore,
                        PageRequest.of(0, batchSize)
                );

        int deletedCount = 0;

        for (AffiliationVerificationDocument document : dueDocuments) {

            if (!isEligibleForDeletion(document, cutoff)) {
                continue;
            }

            try {
                // deleteIfExists makes this safe to retry if the file was
                // removed but the previous database transaction did not commit.
                storageService.delete(
                        document.getStorageKey(),
                        document.getContentType()
                );
            } catch (RuntimeException storageFailure) {
                // Keep deleted_at NULL and persist an attempt timestamp. The
                // row becomes eligible again after the configured backoff.
                document.setDeletionAttemptedAt(now);
                documentRepository.save(document);

                LOGGER.error(
                        "Unable to delete an expired private verification image. "
                                + "The document will be retried after the configured backoff. "
                                + "Document ID: {}",
                        document.getId(),
                        storageFailure
                );
                continue;
            }

            // Only record deletion after the physical deletion succeeded.
            // If the transaction rolls back, a later run safely retries.
            document.setDeletedAt(now);
            documentRepository.save(document);
            deletedCount++;
        }

        if (deletedCount > 0) {
            LOGGER.info(
                    "Private verification document retention cleanup marked {} image(s) deleted.",
                    deletedCount
            );
        }

        return deletedCount;
    }

    private boolean isEligibleForDeletion(
            AffiliationVerificationDocument document,
            Instant cutoff
    ) {

        if (document == null || document.getDeletedAt() != null) {
            return false;
        }

        VerificationRecord record = document.getVerificationRecord();

        if (record == null || record.getReviewedAt() == null) {
            return false;
        }

        boolean hasFinalDecision =
                record.getStatus() == VerificationStatus.VERIFIED
                        || record.getStatus() == VerificationStatus.REJECTED;

        return hasFinalDecision
                && !record.getReviewedAt().isAfter(cutoff);
    }
}
