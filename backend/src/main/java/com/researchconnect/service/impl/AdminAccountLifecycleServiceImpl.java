package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAccountLifecycleAuditHistoryResponse;
import com.researchconnect.dto.AdminAccountLifecycleAuditItem;
import com.researchconnect.entity.AccountLifecycleAuditEvent;
import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountLifecycleActionType;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.AccountLifecycleAuditEventRepository;
import com.researchconnect.repository.AccountLifecycleDataPseudonymizationRepository;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import com.researchconnect.repository.AdminAccountLifecycleRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.RateLimitBucketRepository;
import com.researchconnect.service.RateLimitDigestService;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.service.AdminAccountLifecycleService;
import com.researchconnect.service.AdminAuthorizationService;
import com.researchconnect.service.impl.PrivateVerificationDocumentStorageService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AdminAccountLifecycleServiceImpl
        implements AdminAccountLifecycleService {

    private static final String REQUIRED_CONFIRMATION = "DEACTIVATE";

    private static final String REQUIRED_REACTIVATION_CONFIRMATION = "REACTIVATE";

    private static final String REQUIRED_DELETION_CONFIRMATION = "DELETE";

    private static final List<AccountStatus> DELETION_ELIGIBLE_STATUSES = List.of(
            AccountStatus.ACTIVE,
            AccountStatus.SUSPENDED,
            AccountStatus.DEACTIVATED
    );

    private static final int MIN_REASON_LENGTH = 10;

    private static final int MAX_REASON_LENGTH = 1000;

    private final AdminAuthorizationService adminAuthorizationService;

    private final AdminAccountLifecycleRepository lifecycleRepository;

    private final AccountLifecycleAuditEventRepository auditRepository;

    private final UserRepository userRepository;

    private final AccountLifecycleDataPseudonymizationRepository pseudonymizationRepository;

    private final AffiliationRepository affiliationRepository;

    private final AffiliationVerificationDocumentRepository documentRepository;

    private final PrivateVerificationDocumentStorageService documentStorageService;

    private final PasswordEncoder passwordEncoder;

    private final RateLimitBucketRepository rateLimitBucketRepository;

    private final RateLimitDigestService rateLimitDigestService;

    private final Clock clock;

    public AdminAccountLifecycleServiceImpl(
            AdminAuthorizationService adminAuthorizationService,
            AdminAccountLifecycleRepository lifecycleRepository,
            AccountLifecycleAuditEventRepository auditRepository,
            UserRepository userRepository,
            AccountLifecycleDataPseudonymizationRepository pseudonymizationRepository,
            AffiliationRepository affiliationRepository,
            AffiliationVerificationDocumentRepository documentRepository,
            PrivateVerificationDocumentStorageService documentStorageService,
            PasswordEncoder passwordEncoder,
            RateLimitBucketRepository rateLimitBucketRepository,
            RateLimitDigestService rateLimitDigestService,
            Clock clock
    ) {
        this.adminAuthorizationService = adminAuthorizationService;
        this.lifecycleRepository = lifecycleRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.pseudonymizationRepository = pseudonymizationRepository;
        this.affiliationRepository = affiliationRepository;
        this.documentRepository = documentRepository;
        this.documentStorageService = documentStorageService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimitBucketRepository = rateLimitBucketRepository;
        this.rateLimitDigestService = rateLimitDigestService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void deactivateAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    ) {

        // 1. Verify that the requesting account is an active Admin.
        adminAuthorizationService.requireActiveAdmin(
                authenticatedAdminId
        );

        // 2. Validate target identifier.
        if (targetUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target user ID is required."
            );
        }

        // 3. Require explicit administrative confirmation.
        validateConfirmation(confirmation);

        // 4. Validate and normalize the administrative reason.
        String normalizedReason = normalizeReason(reason);

        // 5. Lock and retrieve only an eligible ACTIVE
        // Student/Faculty account.
        //
        // Admin and mixed-role accounts are excluded
        // by the repository query itself.

        User target = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        targetUserId,
                        AccountStatus.ACTIVE
                )
                .orElseThrow(this::eligibleAccountNotFound);

        // 6. Load the authenticated Admin for audit attribution.
        User actor = userRepository.findById(authenticatedAdminId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Administrator access is no longer permitted."
                ));

        // 7. Capture the previous account status.
        AccountStatus previousStatus = target.getAccountStatus();

        // 8. Deactivate the target account.
        target.setAccountStatus(AccountStatus.DEACTIVATED);

        // 9. Invalidate previously authenticated sessions.
        //
        // CredentialVersionValidationFilter compares this value
        // with the version stored in the authenticated principal.

        target.setCredentialVersion(
                Math.addExact(target.getCredentialVersion(), 1L)
        );

        // 10. Create the immutable lifecycle audit event.
        AccountLifecycleAuditEvent auditEvent =
                new AccountLifecycleAuditEvent();

        auditEvent.setActor(actor);
        auditEvent.setTarget(target);

        auditEvent.setActorUsernameSnapshot(
                actor.getUsername()
        );

        auditEvent.setActionType(
                AccountLifecycleActionType.ACCOUNT_DEACTIVATED
        );

        auditEvent.setPreviousStatus(previousStatus);
        auditEvent.setNewStatus(AccountStatus.DEACTIVATED);

        auditEvent.setReason(normalizedReason);

        // 11. Persist the audit event.
        //
        // If this operation fails, the surrounding transaction
        // rolls back the account status and credential version too.

        auditRepository.save(auditEvent);

        // The managed User entity is updated through JPA dirty checking.
        // No explicit UserRepository.save(target) is required.
    }

    @Override
    @Transactional
    public void reactivateAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    ) {

        // 1. Verify that the requesting account is an active Admin.
        adminAuthorizationService.requireActiveAdmin(
                authenticatedAdminId
        );

        // 2. Validate target identifier.
        if (targetUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target user ID is required."
            );
        }

        // 3. Require explicit reactivation confirmation.
        if (confirmation == null
                || !REQUIRED_REACTIVATION_CONFIRMATION.equals(
                confirmation.trim()
        )) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Type REACTIVATE to confirm this operation."
            );
        }

        // 4. Validate administrative reason.
        String normalizedReason = normalizeReason(reason);

        // 5. Retrieve and lock only a DEACTIVATED
        // Student/Faculty account.
        //
        // Repository excludes every account with the ADMIN role.

        User target = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        targetUserId,
                        AccountStatus.DEACTIVATED
                )
                .orElseThrow(this::eligibleDeactivatedAccountNotFound);

        // 6. Load the authenticated Admin.
        User actor = userRepository.findById(authenticatedAdminId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Administrator access is no longer permitted."
                ));

        // 7. Capture previous status.
        AccountStatus previousStatus = target.getAccountStatus();

        // 8. Reactivate the account.
        target.setAccountStatus(AccountStatus.ACTIVE);

        // 9. Invalidate previous sessions.
        // User must authenticate again.

        target.setCredentialVersion(
                Math.addExact(target.getCredentialVersion(), 1L)
        );

        // 10. Create lifecycle audit event.
        AccountLifecycleAuditEvent auditEvent =
                new AccountLifecycleAuditEvent();

        auditEvent.setActor(actor);
        auditEvent.setTarget(target);

        auditEvent.setActorUsernameSnapshot(
                actor.getUsername()
        );

        auditEvent.setActionType(
                AccountLifecycleActionType.ACCOUNT_REACTIVATED
        );

        auditEvent.setPreviousStatus(previousStatus);
        auditEvent.setNewStatus(AccountStatus.ACTIVE);

        auditEvent.setReason(normalizedReason);

        // 11. Persist audit event within the same transaction.
        auditRepository.save(auditEvent);

        // Managed User entity is updated through JPA dirty checking.
    }

    @Override
    @Transactional
    public void pseudonymizeAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    ) {

        // 1. Verify the actor is an active Admin in the database.
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        if (targetUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target user ID is required."
            );
        }

        // A database CHECK also rejects self-targeted audit events; reject
        // earlier so the client receives a deliberate authorization error.
        if (authenticatedAdminId != null
                && authenticatedAdminId.equals(targetUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "An administrator cannot pseudonymize their own account through this operation."
            );
        }

        if (confirmation == null
                || !REQUIRED_DELETION_CONFIRMATION.equals(confirmation.trim())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Type DELETE to confirm permanent account pseudonymization."
            );
        }

        String normalizedReason = normalizeReason(reason);

        // 2. Lock the target and accept only non-terminal Student/Faculty
        // accounts. Any account that also has ADMIN is excluded in SQL.
        User target = lifecycleRepository
                .findEligibleResearcherForDeletionByIdForUpdate(
                        targetUserId,
                        DELETION_ELIGIBLE_STATUSES
                )
                .orElseThrow(this::eligibleResearcherNotFound);

        String formerUsername = target.getUsername();
        String formerEmail = target.getEmail();
        String formerDisplayName =
                pseudonymizationRepository.findResearcherDisplayName(targetUserId);

        // Avoid copying the target's known direct identifiers into the
        // permanent lifecycle audit reason. The API operator is also instructed
        // not to include other personal identifiers or secrets in free text.
        String normalizedReasonLower = normalizedReason.toLowerCase(Locale.ROOT);
        boolean containsKnownIdentifier =
                normalizedReasonLower.contains(formerUsername.toLowerCase(Locale.ROOT))
                        || normalizedReasonLower.contains(formerEmail.toLowerCase(Locale.ROOT))
                        || (formerDisplayName != null
                        && !formerDisplayName.isBlank()
                        && normalizedReasonLower.contains(
                                formerDisplayName.toLowerCase(Locale.ROOT)
                        ));

        if (containsKnownIdentifier) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The deletion reason must not contain the target's username, email, or profile display name."
            );
        }

        // 3. Load the Admin actor for the immutable audit record.
        User actor = userRepository.findById(authenticatedAdminId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Administrator access is no longer permitted."
                ));

        Instant deletedAt = clock.instant();
        String pseudonymUsername = pseudonymUsername(targetUserId);
        String pseudonymEmail = pseudonymEmail(targetUserId);

        // 4. Lock every affiliation before touching verification documents or
        // notifications. Upload and Admin review lock these same affiliation
        // rows. This serializes in-flight uploads/reviews with pseudonymization
        // so no new document or pending decision email can appear after cleanup.
        affiliationRepository.findAllByUserIdForUpdate(targetUserId);

        // 5. Lock all private-document metadata, including records whose
        // image bytes were removed earlier by the normal retention worker.
        // The image checksum is also a stable fingerprint and must be erased.
        List<AffiliationVerificationDocument> documents =
                documentRepository
                        .findAllDocumentsByVerificationOwnerForUpdate(targetUserId);

        try {
            for (AffiliationVerificationDocument document : documents) {
                if (document.getDeletedAt() == null) {
                    // deleteIfExists is idempotent: if a later DB operation
                    // rolls back, a retry safely handles already-removed bytes.
                    documentStorageService.delete(
                            document.getStorageKey(),
                            document.getContentType()
                    );
                    document.setDeletedAt(deletedAt);
                }

                // Retain the metadata relationship but erase the image's
                // content fingerprint for both newly and previously deleted files.
                document.setSha256Hex("0".repeat(64));
            }
        } catch (RuntimeException storageFailure) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Private verification documents could not be removed. The account deletion was not committed.",
                    storageFailure
            );
        }

        // 6. Capture the existing OTP challenge IDs before pseudonymizing
        // their email. The following UPDATE locks those challenge rows and
        // serializes with any in-flight OTP verification.
        List<UUID> challengeIds =
                pseudonymizationRepository.findEmailOtpChallengeIds(formerEmail);

        pseudonymizationRepository.pseudonymizeEmailOtpChallengeHistory(
                formerEmail,
                pseudonymEmail
        );
        pseudonymizationRepository.revokeEmailBasedAuthenticationTokens(
                pseudonymEmail
        );

        // Remove account-specific HMAC rate-limit artifacts. Shared IP
        // buckets are deliberately retained because they represent many users.
        deleteRateLimitBuckets(RateLimitBucketType.OTP_REQUEST_EMAIL, formerEmail);
        deleteRateLimitBuckets(RateLimitBucketType.OTP_VERIFY_EMAIL, formerEmail);
        for (UUID challengeId : challengeIds) {
            deleteRateLimitBuckets(
                    RateLimitBucketType.OTP_VERIFY_CHALLENGE,
                    challengeId.toString()
            );
        }
        deleteRateLimitBuckets(
                RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                targetUserId.toString()
        );
        deleteRateLimitBuckets(
                RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY,
                targetUserId.toString()
        );

        // 7. Remove direct identity data from notification and free-text
        // verification records while retaining verification outcomes.
        pseudonymizationRepository.redactVerificationNotificationOutbox(
                targetUserId,
                pseudonymEmail,
                pseudonymUsername
        );
        pseudonymizationRepository.redactVerificationDecisionReasons(targetUserId);
        pseudonymizationRepository.redactOpportunityApplicationContent(targetUserId);
        pseudonymizationRepository.redactOpportunityInvitationContent(targetUserId);
        pseudonymizationRepository.pseudonymizeProjectInvitationsAndMemberships(targetUserId);
        pseudonymizationRepository.redactCollaborationEmailOutbox(
                targetUserId,
                pseudonymEmail,
                pseudonymUsername
        );
        pseudonymizationRepository.expirePendingVerificationRecords(targetUserId);
        pseudonymizationRepository.redactAffiliationVerificationAuditEvents(
                targetUserId,
                pseudonymUsername
        );
        pseudonymizationRepository.redactPriorLifecycleReasons(targetUserId);

        // 8. Keep affiliation outcome/history, but remove granular academic
        // identifiers and mark the affiliation rows as historical.
        pseudonymizationRepository.pseudonymizeAffiliationDetails(targetUserId);
        pseudonymizationRepository.pseudonymizeResearcherProfile(targetUserId);
        pseudonymizationRepository.pseudonymizeResearchProjectWorkspace(targetUserId);
        pseudonymizationRepository.pseudonymizeProjectCollaboration(targetUserId);

        // 9. Turn the user row into a non-loginable pseudonymous tombstone.
        // Roles, UUID, verification records and historical relationships stay.
        AccountStatus previousStatus = target.getAccountStatus();
        target.setUsername(pseudonymUsername);
        target.setEmail(pseudonymEmail);
        target.setPasswordHash(passwordEncoder.encode(randomUnusablePassword()));
        target.setAccountStatus(AccountStatus.DELETED);
        target.setDeletedAt(deletedAt);
        target.setLastLoginAt(null);
        target.setCredentialVersion(
                Math.addExact(target.getCredentialVersion(), 1L)
        );

        // 10. Record the irreversible action in the same transaction.
        AccountLifecycleAuditEvent auditEvent =
                new AccountLifecycleAuditEvent();

        auditEvent.setActor(actor);
        auditEvent.setTarget(target);
        auditEvent.setActorUsernameSnapshot(actor.getUsername());
        auditEvent.setActionType(
                AccountLifecycleActionType.ACCOUNT_PSEUDONYMIZED
        );
        auditEvent.setPreviousStatus(previousStatus);
        auditEvent.setNewStatus(AccountStatus.DELETED);
        auditEvent.setReason(normalizedReason);

        auditRepository.save(auditEvent);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminAccountLifecycleAuditHistoryResponse getAccountLifecycleAuditHistory(
            UUID authenticatedAdminId,
            UUID targetUserId,
            int page,
            int size
    ) {

        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        if (targetUserId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Target user ID is required."
            );
        }

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100."
            );
        }

        if (!lifecycleRepository.existsEligibleResearcherById(targetUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Eligible Student/Faculty account was not found."
            );
        }

        Page<AccountLifecycleAuditEvent> auditPage =
                auditRepository.findAllByTarget_IdOrderByOccurredAtDescIdDesc(
                        targetUserId,
                        PageRequest.of(page, size)
                );

        List<AdminAccountLifecycleAuditItem> items = auditPage.getContent()
                .stream()
                .map(event -> new AdminAccountLifecycleAuditItem(
                        event.getActorUsernameSnapshot(),
                        event.getActionType(),
                        event.getPreviousStatus(),
                        event.getNewStatus(),
                        event.getReason(),
                        event.getOccurredAt()
                ))
                .toList();

        return new AdminAccountLifecycleAuditHistoryResponse(
                items,
                auditPage.getNumber(),
                auditPage.getSize(),
                auditPage.getTotalElements(),
                auditPage.getTotalPages(),
                auditPage.isFirst(),
                auditPage.isLast()
        );
    }

    private void deleteRateLimitBuckets(
            RateLimitBucketType bucketType,
            String subject
    ) {
        byte[] digest = rateLimitDigestService.createDigest(bucketType, subject);
        try {
            rateLimitBucketRepository.deleteByBucketTypeAndSubjectDigest(
                    bucketType,
                    digest
            );
        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    private String pseudonymUsername(UUID userId) {
        return "deleted_" + userId.toString().replace("-", "")
                .substring(0, 24)
                .toLowerCase(Locale.ROOT);
    }

    private String pseudonymEmail(UUID userId) {
        return "deleted+" + userId + "@deleted.invalid";
    }

    private String randomUnusablePassword() {
        // 64 random hexadecimal characters; BCrypt's 72-byte input limit
        // is respected and the raw value is never persisted or returned.
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    private ResponseStatusException eligibleResearcherNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Eligible Student/Faculty account was not found or is already deleted."
        );
    }

    private ResponseStatusException eligibleDeactivatedAccountNotFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Eligible deactivated Student/Faculty account was not found."
        );
    }

    private void validateConfirmation(String confirmation) {

        if (confirmation == null
                || !REQUIRED_CONFIRMATION.equals(confirmation.trim())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Type DEACTIVATE to confirm this operation."
            );
        }
    }

    private String normalizeReason(String reason) {

        if (reason == null) {
            throw invalidReason();
        }

        String normalized = reason.trim();

        if (normalized.length() < MIN_REASON_LENGTH
                || normalized.length() > MAX_REASON_LENGTH
                || normalized.chars().anyMatch(Character::isISOControl)) {

            throw invalidReason();
        }

        return normalized;
    }

    private ResponseStatusException invalidReason() {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Reason must contain between 10 and 1000 characters."
        );
    }

    private ResponseStatusException eligibleAccountNotFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Eligible active Student/Faculty account was not found."
        );
    }
}