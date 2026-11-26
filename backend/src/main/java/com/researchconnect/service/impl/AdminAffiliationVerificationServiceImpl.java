package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAffiliationVerificationDecisionRequest;
import com.researchconnect.dto.AdminAffiliationVerificationAuditHistoryResponse;
import com.researchconnect.dto.AdminAffiliationVerificationAuditItem;
import com.researchconnect.dto.AdminAffiliationVerificationDecisionResponse;
import com.researchconnect.dto.AdminAffiliationVerificationQueueItem;
import com.researchconnect.dto.AdminAffiliationVerificationQueueResponse;
import com.researchconnect.dto.PrivateVerificationDocumentContent;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationAuditEvent;
import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.User;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AdminAffiliationVerificationDecision;
import com.researchconnect.enums.AffiliationVerificationAuditEventType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.AffiliationVerificationAuditEventRepository;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.VerificationRecordRepository;
import com.researchconnect.service.AdminAffiliationVerificationService;
import com.researchconnect.service.AffiliationVerificationEmailNotificationService;
import com.researchconnect.service.AdminAuthorizationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class AdminAffiliationVerificationServiceImpl
        implements AdminAffiliationVerificationService {

    private static final String DIU_CODE = "DIU";

    private static final String ID_CARD_SUBMITTED =
            "ID_CARD_SUBMITTED";

    private static final String ADMIN_ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    private static final int MAX_PAGE_SIZE = 50;

    private static final int MAX_AUDIT_PAGE_SIZE = 100;

    private static final int MIN_REASON_LENGTH = 10;

    private static final int MAX_REASON_LENGTH = 1000;

    private final AdminAuthorizationService adminAuthorizationService;

    private final VerificationRecordRepository verificationRecordRepository;

    private final AffiliationRepository affiliationRepository;

    private final AffiliationVerificationDocumentRepository documentRepository;

    private final AffiliationVerificationAuditEventRepository auditEventRepository;

    private final PrivateVerificationDocumentStorageService storageService;

    private final UserRepository userRepository;

    private final AffiliationVerificationEmailNotificationService notificationService;

    public AdminAffiliationVerificationServiceImpl(
            AdminAuthorizationService adminAuthorizationService,
            VerificationRecordRepository verificationRecordRepository,
            AffiliationRepository affiliationRepository,
            AffiliationVerificationDocumentRepository documentRepository,
            AffiliationVerificationAuditEventRepository auditEventRepository,
            PrivateVerificationDocumentStorageService storageService,
            UserRepository userRepository,
            AffiliationVerificationEmailNotificationService notificationService
    ) {
        this.adminAuthorizationService = adminAuthorizationService;
        this.verificationRecordRepository = verificationRecordRepository;
        this.affiliationRepository = affiliationRepository;
        this.documentRepository = documentRepository;
        this.auditEventRepository = auditEventRepository;
        this.storageService = storageService;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    // ==========================================
    // 1. GET PENDING ID-CARD VERIFICATION QUEUE
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public AdminAffiliationVerificationQueueResponse getPendingQueue(
            UUID authenticatedAdminId,
            int page,
            int size
    ) {

        adminAuthorizationService.requireActiveAdmin(
                authenticatedAdminId
        );

        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50."
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<AdminAffiliationVerificationQueueItem> result =
                verificationRecordRepository
                        .findPendingIdCardSubmissions(pageable);

        return new AdminAffiliationVerificationQueueResponse(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext()
        );
    }

    // ==========================================
    // 2. VIEW PRIVATE ID-CARD DOCUMENT
    // ==========================================

    @Override
    @Transactional
    public PrivateVerificationDocumentContent getPendingDocument(
            UUID authenticatedAdminId,
            UUID verificationRecordId
    ) {

        adminAuthorizationService.requireActiveAdmin(
                authenticatedAdminId
        );

        ReviewContext context =
                lockPendingReviewContext(verificationRecordId);

        preventSelfReview(
                authenticatedAdminId,
                context.record().getUser().getId()
        );

        AffiliationVerificationDocument document =
                findActiveDocument(verificationRecordId);

        verifyDocumentOwner(
                document,
                context.record().getUser().getId()
        );

        final byte[] imageBytes;

        try {

            imageBytes = storageService.read(
                    document.getStorageKey(),
                    document.getContentType(),
                    document.getSha256Hex()
            );

        } catch (IllegalStateException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Private verification document is temporarily unavailable."
            );
        }

        User adminActor = userRepository.findById(authenticatedAdminId)
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.FORBIDDEN,
                                "Administrator account is unavailable."
                        )
                );

        // Persist the audit event before returning the sensitive image bytes.
        saveAuditEvent(
                context.record(),
                document,
                adminActor,
                AffiliationVerificationAuditEventType.DOCUMENT_VIEWED,
                null
        );

        return new PrivateVerificationDocumentContent(
                imageBytes,
                document.getContentType()
        );
    }

    // ==========================================
    // 3. APPROVE OR REJECT AFFILIATION
    // ==========================================

    @Override
    @Transactional
    public AdminAffiliationVerificationDecisionResponse decide(
            UUID authenticatedAdminId,
            UUID verificationRecordId,
            AdminAffiliationVerificationDecisionRequest request
    ) {

        adminAuthorizationService.requireActiveAdmin(
                authenticatedAdminId
        );

        validateDecisionRequest(request);

        ReviewContext context =
                lockPendingReviewContext(verificationRecordId);

        VerificationRecord record = context.record();

        Affiliation affiliation = context.affiliation();

        preventSelfReview(
                authenticatedAdminId,
                record.getUser().getId()
        );

        AffiliationVerificationDocument document =
                findActiveDocument(verificationRecordId);

        verifyDocumentOwner(
                document,
                record.getUser().getId()
        );

        User reviewer = userRepository.findById(authenticatedAdminId)
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.FORBIDDEN,
                                "Administrator account is unavailable."
                        )
                );

        Instant reviewedAt = Instant.now();

        VerificationStatus finalStatus;

        if (request.decision()
                == AdminAffiliationVerificationDecision.APPROVE) {

            finalStatus = VerificationStatus.VERIFIED;

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.VERIFIED
            );

            affiliation.setVerifiedAt(reviewedAt);
            affiliation.setVerifiedBy(reviewer);

            // A successful approval closes this verification cycle. Future
            // profile changes may require a fresh cycle with a fresh attempt cap.
            affiliation.setVerificationDocumentAttempts(0);

        } else {

            finalStatus = VerificationStatus.REJECTED;

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.REJECTED
            );

            affiliation.setVerifiedAt(null);
            affiliation.setVerifiedBy(null);
        }

        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(finalStatus);
        record.setReviewer(reviewer);
        record.setReviewedAt(reviewedAt);
        record.setDecisionReason(request.reason().strip());

        /*
         * Both changes occur in the same database transaction.
         * A failure causes both changes to roll back.
         */

        verificationRecordRepository.saveAndFlush(record);

        affiliationRepository.saveAndFlush(affiliation);

        AffiliationVerificationAuditEventType auditEventType =
                request.decision() == AdminAffiliationVerificationDecision.APPROVE
                        ? AffiliationVerificationAuditEventType.DECISION_APPROVED
                        : AffiliationVerificationAuditEventType.DECISION_REJECTED;

        saveAuditEvent(
                record,
                document,
                reviewer,
                auditEventType,
                record.getDecisionReason()
        );

        // Queue the email in the same transaction as the verification decision
        // and audit event. SMTP delivery happens asynchronously after commit.
        notificationService.queueDecisionNotification(
                record,
                affiliation
        );

        return new AdminAffiliationVerificationDecisionResponse(
                record.getId(),
                affiliation.getId(),
                record.getStatus(),
                request.decision(),
                record.getDecisionReason(),
                reviewer.getId(),
                reviewedAt
        );
    }

    // ==========================================
    // 4. READ PRIVILEGED AUDIT HISTORY
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public AdminAffiliationVerificationAuditHistoryResponse getAuditHistory(
            UUID authenticatedAdminId,
            UUID verificationRecordId,
            int page,
            int size
    ) {

        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        if (verificationRecordId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Verification record ID is required."
            );
        }

        if (page < 0 || size < 1 || size > MAX_AUDIT_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100."
            );
        }

        if (!verificationRecordRepository.existsById(verificationRecordId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Verification request not found."
            );
        }

        Page<AffiliationVerificationAuditEvent> result =
                auditEventRepository
                        .findAllByVerificationRecord_IdOrderByOccurredAtDescIdDesc(
                                verificationRecordId,
                                PageRequest.of(page, size)
                        );

        return new AdminAffiliationVerificationAuditHistoryResponse(
                result.getContent().stream()
                        .map(this::toAuditItem)
                        .toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext()
        );
    }

    private AdminAffiliationVerificationAuditItem toAuditItem(
            AffiliationVerificationAuditEvent event
    ) {

        return new AdminAffiliationVerificationAuditItem(
                event.getId(),
                event.getVerificationRecord().getId(),
                event.getDocument().getId(),
                event.getActor().getId(),
                event.getActorUsername(),
                event.getEventType(),
                event.getReason(),
                event.getOccurredAt()
        );
    }

    private void saveAuditEvent(
            VerificationRecord record,
            AffiliationVerificationDocument document,
            User actor,
            AffiliationVerificationAuditEventType eventType,
            String reason
    ) {

        AffiliationVerificationAuditEvent event =
                new AffiliationVerificationAuditEvent();

        event.setVerificationRecord(record);
        event.setDocument(document);
        event.setActor(actor);
        event.setActorUsername(actor.getUsername());
        event.setEventType(eventType);
        event.setReason(reason);
        event.setOccurredAt(Instant.now());

        // The audit write shares the same transaction as the protected action.
        // The transaction must commit before the service proxy returns to the
        // controller, so a persistence failure prevents the image response or
        // causes the corresponding decision to roll back.
        auditEventRepository.save(event);
    }

    // ==========================================
    // LOCK AND VALIDATE REVIEW CONTEXT
    // ==========================================

    private ReviewContext lockPendingReviewContext(
            UUID verificationRecordId
    ) {

        if (verificationRecordId == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Verification record ID is required."
            );
        }

        /*
         * Read only the affiliation ID first.
         * Do not load the verification entity before acquiring locks.
         *
         * Required lock order:
         * 1. Affiliation
         * 2. Verification record
         */

        UUID affiliationId =
                verificationRecordRepository
                        .findAffiliationIdById(verificationRecordId)
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Verification request not found."
                                )
                        );

        Affiliation affiliation =
                affiliationRepository.findByIdForUpdate(affiliationId)
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Affiliation not found."
                                )
                        );

        VerificationRecord record =
                verificationRecordRepository.findByIdForUpdate(
                                verificationRecordId
                        )
                        .orElseThrow(
                                () -> new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Verification request not found."
                                )
                        );

        // Verify relationships again after acquiring both locks.

        if (record.getAffiliation() == null
                || !record.getAffiliation().getId()
                .equals(affiliation.getId())
                || !record.getUser().getId()
                .equals(affiliation.getUser().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Verification request ownership is inconsistent."
            );
        }

        if (!DIU_CODE.equals(affiliation.getInstitutionCode())
                || !affiliation.isCurrent()
                || affiliation.getVerificationStatus()
                != AffiliationVerificationStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only current pending DIU affiliations can be reviewed."
            );
        }

        if (!ID_CARD_SUBMITTED.equals(
                record.getVerificationMethod()
        )
                || record.getStatus() != VerificationStatus.PENDING
                || record.getReviewer() != null
                || record.getReviewedAt() != null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This verification request is not awaiting ID-card review."
            );
        }

        if (!isClaimTypeMatching(affiliation, record)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Verification claim does not match the affiliation type."
            );
        }

        return new ReviewContext(
                affiliation,
                record
        );
    }

    // ==========================================
    // FIND ACTIVE PRIVATE DOCUMENT
    // ==========================================

    private AffiliationVerificationDocument findActiveDocument(
            UUID verificationRecordId
    ) {

        return documentRepository
                .findByVerificationRecord_IdAndDeletedAtIsNull(
                        verificationRecordId
                )
                .orElseThrow(
                        () -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Active verification document not found."
                        )
                );
    }

    // ==========================================
    // VERIFY DOCUMENT OWNER
    // ==========================================

    private void verifyDocumentOwner(
            AffiliationVerificationDocument document,
            UUID expectedUserId
    ) {

        if (!document.getUploadedBy().getId().equals(expectedUserId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Verification document ownership is inconsistent."
            );
        }
    }

    // ==========================================
    // PREVENT SELF-REVIEW
    // ==========================================

    private void preventSelfReview(
            UUID authenticatedAdminId,
            UUID documentOwnerId
    ) {

        if (authenticatedAdminId.equals(documentOwnerId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Administrators cannot review their own affiliations."
            );
        }
    }

    // ==========================================
    // CLAIM TYPE VALIDATION
    // ==========================================

    private boolean isClaimTypeMatching(
            Affiliation affiliation,
            VerificationRecord record
    ) {

        VerificationClaimType expectedClaimType =
                switch (affiliation.getAffiliationType()) {

                    case STUDENT ->
                            VerificationClaimType.STUDENT_AFFILIATION;

                    case FACULTY ->
                            VerificationClaimType.FACULTY_AFFILIATION;
                };

        return expectedClaimType == record.getClaimType();
    }

    // ==========================================
    // DECISION REQUEST VALIDATION
    // ==========================================

    private void validateDecisionRequest(
            AdminAffiliationVerificationDecisionRequest request
    ) {

        if (request == null || request.decision() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid approval or rejection decision is required."
            );
        }

        String reason = request.reason();

        if (reason == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A decision reason is required."
            );
        }

        String normalizedReason = reason.strip();

        if (normalizedReason.length() < MIN_REASON_LENGTH
                || normalizedReason.length() > MAX_REASON_LENGTH
                || normalizedReason.chars().anyMatch(
                Character::isISOControl
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Decision reason must contain 10 to 1000 valid characters."
            );
        }
    }

    // ==========================================
    // INTERNAL REVIEW CONTEXT
    // ==========================================

    private record ReviewContext(
            Affiliation affiliation,
            VerificationRecord record
    ) {
    }
}