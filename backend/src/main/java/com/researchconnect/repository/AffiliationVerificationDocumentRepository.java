
package com.researchconnect.repository;

import com.researchconnect.entity.AffiliationVerificationDocument;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AffiliationVerificationDocumentRepository
        extends JpaRepository<AffiliationVerificationDocument, UUID> {

    Optional<AffiliationVerificationDocument>
    findByVerificationRecord_IdAndDeletedAtIsNull(
            UUID verificationRecordId
    );

    // Select reviewed documents whose retention period has elapsed.
    // Rows are locked so two application instances cannot purge the same
    // metadata concurrently. Pageable limits each cleanup batch.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT document
            FROM AffiliationVerificationDocument document
            JOIN FETCH document.verificationRecord record
            WHERE document.deletedAt IS NULL
              AND record.reviewedAt IS NOT NULL
              AND record.reviewedAt <= :cutoff
              AND (
                    document.deletionAttemptedAt IS NULL
                    OR document.deletionAttemptedAt <= :retryBefore
              )
              AND record.status IN (
                    com.researchconnect.enums.VerificationStatus.VERIFIED,
                    com.researchconnect.enums.VerificationStatus.REJECTED
              )
            ORDER BY record.reviewedAt ASC, document.id ASC
            """)
    List<AffiliationVerificationDocument> findReviewedDocumentsDueForDeletion(
            @Param("cutoff") Instant cutoff,
            @Param("retryBefore") Instant retryBefore,
            Pageable pageable
    );

    // A verification request accepts only one document
    // during its entire lifetime, even after document deletion.

    boolean existsByVerificationRecord_Id(
            UUID verificationRecordId
    );


    /**
     * Locks all document metadata belonging to a researcher's verification
     * history, including rows whose bytes were removed by the normal retention
     * worker earlier. Account pseudonymization must scrub the image checksum
     * in every row, not only documents whose bytes are still present.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT document
            FROM AffiliationVerificationDocument document
            JOIN FETCH document.verificationRecord record
            WHERE record.user.id = :userId
            ORDER BY document.uploadedAt ASC, document.id ASC
            """)
    List<AffiliationVerificationDocument> findAllDocumentsByVerificationOwnerForUpdate(
            @Param("userId") UUID userId
    );
}
