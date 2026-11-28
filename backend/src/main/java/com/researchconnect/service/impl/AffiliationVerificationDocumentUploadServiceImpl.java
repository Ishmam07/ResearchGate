package com.researchconnect.service.impl;

import com.researchconnect.configs.AffiliationVerificationPolicyProperties;
import com.researchconnect.dto.AffiliationVerificationDocumentUploadResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import com.researchconnect.repository.VerificationRecordRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.AffiliationVerificationDocumentUploadService;
import com.researchconnect.service.RateLimitService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Service
public class AffiliationVerificationDocumentUploadServiceImpl
        implements AffiliationVerificationDocumentUploadService {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    AffiliationVerificationDocumentUploadServiceImpl.class
            );

    private static final String DIU_CODE = "DIU";

    private static final String EMAIL_OWNERSHIP_OTP =
            "EMAIL_OWNERSHIP_OTP";

    private static final String ID_CARD_REQUIRED =
            "ID_CARD_REQUIRED";

    private static final String ID_CARD_SUBMITTED =
            "ID_CARD_SUBMITTED";

    private static final String ADMIN_ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    private static final Set<String> ELIGIBLE_VERIFICATION_METHODS =
            Set.of(
                    EMAIL_OWNERSHIP_OTP,
                    ID_CARD_REQUIRED
            );

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private VerificationRecordRepository verificationRecordRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AffiliationVerificationDocumentRepository documentRepository;

    @Autowired
    private PrivateVerificationDocumentStorageService storageService;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private AffiliationVerificationPolicyProperties verificationPolicyProperties;

    // ==========================================
    // UPLOAD OR RESUBMIT AFFILIATION DOCUMENT
    // ==========================================

    @Override
    @Transactional
    public AffiliationVerificationDocumentUploadResponse uploadDocument(
            UUID authenticatedUserId,
            UUID affiliationId,
            MultipartFile file
    ) {

        if (authenticatedUserId == null || affiliationId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Authenticated user and affiliation are required."
            );
        }

        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || !TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException(
                    "Document upload requires an active database transaction."
            );
        }

        // Lock the active user first, then the affiliation. Account
        // pseudonymization uses the same users -> affiliations -> documents
        // lock order. This prevents a concurrent upload from storing a new
        // ID-card image after deletion has enumerated retained documents.
        userRepository.findByIdAndAccountStatusForUpdate(
                        authenticatedUserId,
                        AccountStatus.ACTIVE
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only active accounts can upload verification documents."
                ));

        // Admin review uses the same affiliation lock, so upload and review
        // cannot change the same affiliation concurrently.
        Affiliation affiliation =
                affiliationRepository
                        .findCurrentOwnedByIdForUpdate(
                                affiliationId,
                                authenticatedUserId
                        )
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Current affiliation not found."
                                )
                        );

        if (!DIU_CODE.equals(affiliation.getInstitutionCode())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only DIU affiliations can submit verification documents."
            );
        }

        boolean resubmission = false;
        VerificationRecord verificationRecord;

        AffiliationVerificationStatus currentStatus =
                affiliation.getVerificationStatus();

        if (currentStatus != AffiliationVerificationStatus.PENDING
                && currentStatus != AffiliationVerificationStatus.REJECTED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending or rejected affiliations can submit an ID-card document."
            );
        }

        // The affiliation row is already locked, so concurrent uploads for
        // this affiliation cannot bypass the current-cycle attempt counter.
        // The counter is stored on the affiliation, survives retention cleanup,
        // and resets only after a successful Admin approval.
        int previousDocumentAttempts =
                affiliation.getVerificationDocumentAttempts();

        int maximumDocumentAttempts =
                verificationPolicyProperties.getMaxDocumentAttempts();

        if (previousDocumentAttempts >= maximumDocumentAttempts) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The maximum number of ID-card submissions has been reached for this affiliation. Please contact ResearchConnect support."
            );
        }

        if (currentStatus == AffiliationVerificationStatus.PENDING) {

            verificationRecord = findInitialPendingRequest(
                    affiliation,
                    authenticatedUserId
            );

        } else {

            verificationRecord = createResubmissionAttempt(
                    affiliation,
                    authenticatedUserId
            );
            resubmission = true;
        }

        // Persistently rate-limit all eligible upload attempts per account.
        // The rate-limit service uses REQUIRES_NEW, so rejected attempts still
        // consume quota even if the upload transaction later rolls back.
        enforceUploadRateLimits(authenticatedUserId);

        // Validate and normalize the image before changing database state.

        final PrivateVerificationDocumentStorageService.StoredDocument stored;

        try {
            stored = storageService.store(file);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    exception.getMessage()
            );
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Private document storage is currently unavailable."
            );
        }

        registerRollbackCleanup(stored);

        if (resubmission) {
            // A new record preserves the previous review and rejection reason.
            // It is created only after a valid image has been stored.
            verificationRecord =
                    verificationRecordRepository.saveAndFlush(
                            verificationRecord
                    );

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.PENDING
            );
            affiliation.setVerifiedAt(null);
            affiliation.setVerifiedBy(null);
            affiliationRepository.saveAndFlush(affiliation);

        } else {
            // Initial ID-card submission upgrades the existing OTP ownership
            // record. The OTP itself never verifies university affiliation.
            verificationRecord.setVerificationMethod(ID_CARD_SUBMITTED);
            verificationRecord.setStatus(VerificationStatus.PENDING);
            verificationRecord.setReviewer(null);
            verificationRecord.setReviewedAt(null);
            verificationRecord.setDecisionReason(null);

            verificationRecordRepository.saveAndFlush(
                    verificationRecord
            );
        }

        AffiliationVerificationDocument document =
                new AffiliationVerificationDocument();

        document.setVerificationRecord(verificationRecord);
        document.setStorageKey(stored.storageKey());
        document.setContentType(stored.contentType());
        document.setFileSizeBytes(stored.fileSizeBytes());
        document.setSha256Hex(stored.sha256Hex());
        document.setUploadedBy(affiliation.getUser());

        AffiliationVerificationDocument savedDocument =
                documentRepository.saveAndFlush(document);

        affiliation.setVerificationDocumentAttempts(
                previousDocumentAttempts + 1
        );
        affiliationRepository.saveAndFlush(affiliation);

        return new AffiliationVerificationDocumentUploadResponse(
                affiliation.getId(),
                verificationRecord.getId(),
                savedDocument.getId(),
                savedDocument.getContentType(),
                savedDocument.getFileSizeBytes(),
                verificationRecord.getStatus(),
                savedDocument.getUploadedAt()
        );
    }

    // ==========================================
    // ENFORCE PERSISTENT USER UPLOAD RATE LIMITS
    // ==========================================

    private void enforceUploadRateLimits(UUID authenticatedUserId) {

        String subject = authenticatedUserId.toString();

        RateLimitService.RateLimitResult hourlyResult =
                rateLimitService.consume(
                        RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                        subject
                );

        RateLimitService.RateLimitResult dailyResult =
                rateLimitService.consume(
                        RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY,
                        subject
                );

        if (hourlyResult.allowed() && dailyResult.allowed()) {
            return;
        }

        Instant retryAt = null;

        if (!hourlyResult.allowed()) {
            retryAt = hourlyResult.windowEndsAt();
        }

        if (!dailyResult.allowed()
                && (retryAt == null
                || dailyResult.windowEndsAt().isAfter(retryAt))) {
            retryAt = dailyResult.windowEndsAt();
        }

        throw new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Too many ID-card upload attempts for this account. Please retry after "
                        + retryAt
                        + "."
        );
    }

    // ==========================================
    // FIND THE FIRST PENDING UPLOAD REQUEST
    // ==========================================

    private VerificationRecord findInitialPendingRequest(
            Affiliation affiliation,
            UUID authenticatedUserId
    ) {

        VerificationRecord verificationRecord =
                verificationRecordRepository
                        .findFirstByAffiliation_IdAndUser_IdAndStatusAndVerificationMethodInOrderByCreatedAtDescIdDesc(
                                affiliation.getId(),
                                authenticatedUserId,
                                VerificationStatus.PENDING,
                                ELIGIBLE_VERIFICATION_METHODS
                        )
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "No pending verification request is available for document submission."
                                )
                        );

        validateClaimType(affiliation, verificationRecord);

        if (verificationRecord.getReviewer() != null
                || verificationRecord.getReviewedAt() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This verification request has already been reviewed."
            );
        }

        if (documentRepository.existsByVerificationRecord_Id(
                verificationRecord.getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An ID-card document has already been submitted for this request."
            );
        }

        return verificationRecord;
    }

    // ==========================================
    // CREATE A NEW ATTEMPT AFTER ADMIN REJECTION
    // ==========================================

    private VerificationRecord createResubmissionAttempt(
            Affiliation affiliation,
            UUID authenticatedUserId
    ) {

        VerificationRecord previousRecord =
                verificationRecordRepository
                        .findFirstByAffiliation_IdAndUser_IdOrderByCreatedAtDescIdDesc(
                                affiliation.getId(),
                                authenticatedUserId
                        )
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.CONFLICT,
                                        "A rejected verification attempt is required before resubmission."
                                )
                        );

        boolean wasRejectedByAdmin =
                previousRecord.getStatus() == VerificationStatus.REJECTED
                        && ADMIN_ID_CARD_REVIEW.equals(
                                previousRecord.getVerificationMethod()
                        )
                        && previousRecord.getReviewer() != null
                        && previousRecord.getReviewedAt() != null
                        && previousRecord.getDecisionReason() != null
                        && !previousRecord.getDecisionReason().isBlank();

        if (!wasRejectedByAdmin) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Resubmission is available only after an Admin ID-card review rejection."
            );
        }

        validateClaimType(affiliation, previousRecord);

        // A rejected affiliation must not have another open verification
        // request. This protects the review queue from overlapping attempts.

        if (verificationRecordRepository.existsByAffiliation_IdAndStatus(
                affiliation.getId(),
                VerificationStatus.PENDING
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Another verification request is already pending for this affiliation."
            );
        }

        VerificationRecord nextAttempt = new VerificationRecord();
        nextAttempt.setUser(affiliation.getUser());
        nextAttempt.setAffiliation(affiliation);
        nextAttempt.setClaimType(previousRecord.getClaimType());
        nextAttempt.setVerificationMethod(ID_CARD_SUBMITTED);
        nextAttempt.setStatus(VerificationStatus.PENDING);
        nextAttempt.setReviewer(null);
        nextAttempt.setReviewedAt(null);
        nextAttempt.setDecisionReason(null);

        return nextAttempt;
    }

    // ==========================================
    // CLAIM TYPE VALIDATION
    // ==========================================

    private void validateClaimType(
            Affiliation affiliation,
            VerificationRecord verificationRecord
    ) {

        VerificationClaimType expectedClaimType =
                switch (affiliation.getAffiliationType()) {
                    case STUDENT ->
                            VerificationClaimType.STUDENT_AFFILIATION;
                    case FACULTY ->
                            VerificationClaimType.FACULTY_AFFILIATION;
                };

        if (expectedClaimType != verificationRecord.getClaimType()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Verification claim does not match the affiliation type."
            );
        }
    }

    // ==========================================
    // CLEAN UP FILE WHEN DATABASE TRANSACTION FAILS
    // ==========================================

    private void registerRollbackCleanup(
            PrivateVerificationDocumentStorageService.StoredDocument stored
    ) {

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_COMMITTED) {
                            return;
                        }

                        try {
                            storageService.delete(
                                    stored.storageKey(),
                                    stored.contentType()
                            );
                        } catch (RuntimeException cleanupFailure) {
                            LOGGER.error(
                                    "Private verification document cleanup "
                                            + "failed after transaction rollback."
                            );
                        }
                    }
                }
        );
    }
}
