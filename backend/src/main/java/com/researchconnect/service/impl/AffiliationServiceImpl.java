
package com.researchconnect.service.impl;

import com.researchconnect.configs.AffiliationVerificationPolicyProperties;
import com.researchconnect.dto.AffiliationResponse;
import com.researchconnect.dto.AffiliationUpdateRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.VerificationRecordRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.enums.AccountStatus;
import org.springframework.security.access.AccessDeniedException;
import com.researchconnect.service.AffiliationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class AffiliationServiceImpl
        implements AffiliationService {

    private static final String ID_CARD_REQUIRED =
            "ID_CARD_REQUIRED";

    private static final String ADMIN_ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private VerificationRecordRepository verificationRecordRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AffiliationVerificationPolicyProperties verificationPolicyProperties;

    // ==========================================
    // GET MY AFFILIATIONS
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public List<AffiliationResponse> getMyAffiliations(
            UUID authenticatedUserId
    ) {

        return affiliationRepository
                .findAllByUser_IdOrderByCreatedAtDesc(
                        authenticatedUserId
                )
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // ==========================================
    // UPDATE MY CURRENT AFFILIATION
    // ==========================================

    @Override
    @Transactional
    public AffiliationResponse updateMyAffiliation(
            UUID authenticatedUserId,
            UUID affiliationId,
            AffiliationUpdateRequest request
    ) {

        // Acquire the user lock before the affiliation lock. Account
        // pseudonymization uses the same lock order to prevent concurrent
        // affiliation edits from restoring personal data after deletion.
        userRepository.findByIdAndAccountStatusForUpdate(
                        authenticatedUserId,
                        AccountStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException(
                        "Only active accounts can update affiliations."
                ));

        // Find only the authenticated user's current affiliation.
        // The database query also locks the selected record.

        Affiliation affiliation = affiliationRepository
                .findCurrentOwnedByIdForUpdate(
                        affiliationId,
                        authenticatedUserId
                )
                .orElseThrow(
                        ProfileFlowException::profileNotFound
                );

        // Normalize user-provided values.

        String departmentName =
                normalizeOptionalField(request.departmentName());

        String programName =
                normalizeOptionalField(request.programName());

        // Check whether any academic detail actually changed.

        boolean detailsChanged =
                !Objects.equals(
                        affiliation.getDepartmentName(),
                        departmentName
                )
                        || !Objects.equals(
                        affiliation.getProgramName(),
                        programName
                );

        // No unnecessary database update or new verification record.

        if (!detailsChanged) {
            return toResponse(affiliation);
        }

        if (affiliation.getVerificationDocumentAttempts()
                >= verificationPolicyProperties.getMaxDocumentAttempts()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The maximum number of ID-card submissions has been reached. Please contact ResearchConnect support before changing affiliation details."
            );
        }

        // Update only user-editable academic information.

        affiliation.setDepartmentName(departmentName);
        affiliation.setProgramName(programName);

        // Any change requires a fresh affiliation review.
        // Client cannot directly approve the affiliation.

        affiliation.setVerificationStatus(
                AffiliationVerificationStatus.PENDING
        );

        affiliation.setVerifiedAt(null);
        affiliation.setVerifiedBy(null);

        // Preserve old verification history.
        // Supersede previous pending requests.

        supersedePendingVerificationRecords(
                affiliation.getId()
        );

        // Create a new pending verification request.
        // ID card will be uploaded in a separate feature.

        createPendingVerificationRecord(affiliation);

        Affiliation updated =
                affiliationRepository.saveAndFlush(affiliation);

        return toResponse(updated);
    }

    // ==========================================
    // SUPERSEDE PREVIOUS PENDING REQUESTS
    // ==========================================

    private void supersedePendingVerificationRecords(
            UUID affiliationId
    ) {

        List<VerificationRecord> pendingRecords =
                verificationRecordRepository
                        .findAllByAffiliation_IdAndStatusOrderByCreatedAtDesc(
                                affiliationId,
                                VerificationStatus.PENDING
                        );

        for (VerificationRecord record : pendingRecords) {

            record.setStatus(VerificationStatus.EXPIRED);

            record.setDecisionReason(
                    "Previous verification request was superseded because the user updated academic affiliation details."
            );
        }

        if (!pendingRecords.isEmpty()) {
            verificationRecordRepository.saveAll(pendingRecords);
        }
    }

    // ==========================================
    // CREATE NEW PENDING VERIFICATION REQUEST
    // ==========================================

    private void createPendingVerificationRecord(
            Affiliation affiliation
    ) {

        VerificationRecord record = new VerificationRecord();

        record.setUser(affiliation.getUser());
        record.setAffiliation(affiliation);

        record.setClaimType(
                switch (affiliation.getAffiliationType()) {
                    case STUDENT ->
                            VerificationClaimType.STUDENT_AFFILIATION;

                    case FACULTY ->
                            VerificationClaimType.FACULTY_AFFILIATION;
                }
        );

        record.setVerificationMethod(ID_CARD_REQUIRED);

        record.setStatus(VerificationStatus.PENDING);

        record.setReviewer(null);
        record.setReviewedAt(null);
        record.setDecisionReason(null);

        verificationRecordRepository.save(record);
    }

    // ==========================================
    // NORMALIZE OPTIONAL FIELDS
    // ==========================================

    private String normalizeOptionalField(
            String suppliedValue
    ) {

        if (suppliedValue == null) {
            return null;
        }

        String normalized = suppliedValue.strip();

        // An empty value means the user wants to clear the field.

        if (normalized.isEmpty()) {
            return null;
        }

        if (normalized.length() > 150
                || normalized.chars().anyMatch(
                Character::isISOControl
        )) {

            throw ProfileFlowException.invalidProfileInput();
        }

        return normalized;
    }

    // ==========================================
    // ENTITY TO RESPONSE MAPPING
    // ==========================================

    private AffiliationResponse toResponse(
            Affiliation affiliation
    ) {

        VerificationRecord latestRecord =
                verificationRecordRepository
                        .findFirstByAffiliation_IdAndUser_IdOrderByCreatedAtDescIdDesc(
                                affiliation.getId(),
                                affiliation.getUser().getId()
                        )
                        .orElse(null);

        boolean latestRecordWasRejectedByAdmin =
                latestRecord != null
                        && ADMIN_ID_CARD_REVIEW.equals(
                                latestRecord.getVerificationMethod()
                        )
                        && latestRecord.getStatus() == VerificationStatus.REJECTED
                        && latestRecord.getReviewer() != null
                        && latestRecord.getReviewedAt() != null
                        && latestRecord.getDecisionReason() != null
                        && !latestRecord.getDecisionReason().isBlank();

        String latestDecisionReason =
                latestRecordWasRejectedByAdmin
                        ? latestRecord.getDecisionReason()
                        : null;

        boolean hasDocumentAttemptsRemaining =
                affiliation.getVerificationDocumentAttempts()
                        < verificationPolicyProperties.getMaxDocumentAttempts();

        return new AffiliationResponse(
                affiliation.getId(),
                affiliation.getInstitutionCode(),
                affiliation.getInstitutionName(),
                affiliation.getDepartmentName(),
                affiliation.getProgramName(),
                affiliation.getAffiliationType(),
                affiliation.getVerificationStatus(),
                affiliation.isCurrent(),
                affiliation.getVerifiedAt(),
                affiliation.getSubmittedAt(),
                affiliation.getCreatedAt(),
                affiliation.getUpdatedAt(),
                latestDecisionReason,
                latestRecordWasRejectedByAdmin
                        ? latestRecord.getReviewedAt()
                        : null,
                latestRecordWasRejectedByAdmin
                        && affiliation.isCurrent()
                        && "DIU".equals(affiliation.getInstitutionCode())
                        && affiliation.getVerificationStatus()
                        == AffiliationVerificationStatus.REJECTED
                        && hasDocumentAttemptsRemaining
        );
    }
}
