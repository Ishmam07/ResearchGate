package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAccountLifecycleAuditHistoryResponse;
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
import com.researchconnect.service.AdminAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAccountLifecyclePseudonymizationServiceTest {

    private static final Instant DELETED_AT =
            Instant.parse("2026-11-28T08:00:00Z");

    @Mock
    private AdminAuthorizationService adminAuthorizationService;

    @Mock
    private AdminAccountLifecycleRepository lifecycleRepository;

    @Mock
    private AccountLifecycleAuditEventRepository auditRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RateLimitBucketRepository rateLimitBucketRepository;

    @Mock
    private RateLimitDigestService rateLimitDigestService;

    @Mock
    private AccountLifecycleDataPseudonymizationRepository pseudonymizationRepository;

    @Mock
    private AffiliationRepository affiliationRepository;

    @Mock
    private AffiliationVerificationDocumentRepository documentRepository;

    @Mock
    private PrivateVerificationDocumentStorageService documentStorageService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Clock clock;

    @InjectMocks
    private AdminAccountLifecycleServiceImpl service;

    private UUID adminId;
    private UUID targetId;
    private User admin;
    private User target;

    @BeforeEach
    void setUp() {

        adminId = UUID.randomUUID();
        targetId = UUID.randomUUID();

        admin = new User();
        admin.setId(adminId);
        admin.setUsername("platform_admin");
        admin.setAccountStatus(AccountStatus.ACTIVE);

        target = new User();
        target.setId(targetId);
        target.setUsername("student_01");
        target.setEmail("student01@diu.edu.bd");
        target.setPasswordHash("old-password-hash");
        target.setAccountStatus(AccountStatus.DEACTIVATED);
        target.setCredentialVersion(4L);
        target.setLastLoginAt(Instant.parse("2026-11-20T10:00:00Z"));

    }

    @Test
    void pseudonymizesEligibleResearcherAndPersistsAudit() {

        prepareEligibleTarget();
        prepareActorAndDocumentLookup();
        when(clock.instant()).thenReturn(DELETED_AT);
        when(pseudonymizationRepository.findEmailOtpChallengeIds("student01@diu.edu.bd"))
                .thenReturn(List.of(UUID.randomUUID(), UUID.randomUUID()));
        when(rateLimitDigestService.createDigest(any(), anyString()))
                .thenAnswer(invocation -> new byte[32]);
        when(passwordEncoder.encode(anyString()))
                .thenReturn("new-unusable-password-hash");

        service.pseudonymizeAccount(
                adminId,
                targetId,
                "DELETE",
                "Approved permanent account removal request"
        );

        assertEquals(AccountStatus.DELETED, target.getAccountStatus());
        assertEquals(DELETED_AT, target.getDeletedAt());
        assertEquals(5L, target.getCredentialVersion());
        assertEquals("new-unusable-password-hash", target.getPasswordHash());
        assertEquals(null, target.getLastLoginAt());

        assertTrue(target.getUsername().matches("deleted_[0-9a-f]{24}"));
        assertTrue(target.getEmail().matches(
                "deleted\\+[0-9a-f-]{36}@deleted\\.invalid"
        ));
        assertFalse(target.getEmail().equals("student01@diu.edu.bd"));

        verify(documentRepository)
                .findAllDocumentsByVerificationOwnerForUpdate(targetId);
        verify(pseudonymizationRepository)
                .revokeEmailBasedAuthenticationTokens(target.getEmail());
        verify(pseudonymizationRepository)
                .expirePendingVerificationRecords(targetId);
        verify(pseudonymizationRepository)
                .redactAffiliationVerificationAuditEvents(
                        targetId,
                        target.getUsername()
                );
        verify(rateLimitBucketRepository, org.mockito.Mockito.times(6))
                .deleteByBucketTypeAndSubjectDigest(any(), any());
        verify(pseudonymizationRepository)
                .pseudonymizeEmailOtpChallengeHistory(
                        eq("student01@diu.edu.bd"),
                        eq(target.getEmail())
                );
        verify(pseudonymizationRepository)
                .redactVerificationNotificationOutbox(
                        targetId,
                        target.getEmail(),
                        target.getUsername()
                );
        verify(pseudonymizationRepository)
                .redactVerificationDecisionReasons(targetId);
        verify(pseudonymizationRepository)
                .redactPriorLifecycleReasons(targetId);
        verify(pseudonymizationRepository)
                .pseudonymizeAffiliationDetails(targetId);
        verify(pseudonymizationRepository)
                .pseudonymizeResearcherProfile(targetId);

        ArgumentCaptor<AccountLifecycleAuditEvent> captor =
                ArgumentCaptor.forClass(AccountLifecycleAuditEvent.class);

        verify(auditRepository).save(captor.capture());

        AccountLifecycleAuditEvent event = captor.getValue();

        assertEquals(admin, event.getActor());
        assertEquals(target, event.getTarget());
        assertEquals("platform_admin", event.getActorUsernameSnapshot());
        assertEquals(
                AccountLifecycleActionType.ACCOUNT_PSEUDONYMIZED,
                event.getActionType()
        );
        assertEquals(AccountStatus.DEACTIVATED, event.getPreviousStatus());
        assertEquals(AccountStatus.DELETED, event.getNewStatus());
        assertEquals(
                "Approved permanent account removal request",
                event.getReason()
        );
    }

    @Test
    void rejectsAdminOrMixedRoleTargetWhenRepositoryDoesNotFindEligibleResearcher() {

        when(lifecycleRepository.findEligibleResearcherForDeletionByIdForUpdate(
                targetId,
                List.of(
                        AccountStatus.ACTIVE,
                        AccountStatus.SUSPENDED,
                        AccountStatus.DEACTIVATED
                )
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        "Approved permanent account removal request"
                )
        );

        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());
        verifyNoInteractions(documentRepository);
        verifyNoInteractions(pseudonymizationRepository);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void preventsAdministratorFromPseudonymizingTheirOwnAccount() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        adminId,
                        "DELETE",
                        "Approved permanent account removal request"
                )
        );

        assertEquals(HttpStatus.FORBIDDEN.value(), exception.getStatusCode().value());
        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(documentRepository);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void rejectsConfirmationWithoutLookingUpTarget() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE ACCOUNT",
                        "Approved permanent account removal request"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(documentRepository);
    }

    @Test
    void rejectsReasonContainingFormerUsernameOrEmail() {

        prepareEligibleTarget();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        "Delete student01@diu.edu.bd from the platform"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        assertEquals(AccountStatus.DEACTIVATED, target.getAccountStatus());
        verifyNoInteractions(documentRepository);
        verify(pseudonymizationRepository).findResearcherDisplayName(targetId);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void rejectsReasonContainingFormerProfileDisplayName() {

        prepareEligibleTarget();
        when(pseudonymizationRepository.findResearcherDisplayName(targetId))
                .thenReturn("Mst. Fahima Akter");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        "Remove Mst. Fahima Akter account"
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        assertEquals(AccountStatus.DEACTIVATED, target.getAccountStatus());
        verifyNoInteractions(documentRepository);
        verify(pseudonymizationRepository).findResearcherDisplayName(targetId);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void rejectsDeletionReasonContainingControlCharactersBeforeTargetLookup() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        "Approved removal request\nInjected second line"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );
        assertEquals(AccountStatus.DEACTIVATED, target.getAccountStatus());

        // normalizeReason() rejects control characters before any target,
        // profile, document, or audit repository is accessed.
        verify(adminAuthorizationService).requireActiveAdmin(adminId);
        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(pseudonymizationRepository);
        verifyNoInteractions(documentRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
        verifyNoInteractions(affiliationRepository);
        verifyNoInteractions(rateLimitBucketRepository);
        verifyNoInteractions(rateLimitDigestService);
        verifyNoInteractions(documentStorageService);
        verifyNoInteractions(passwordEncoder);
        verifyNoInteractions(clock);
    }

    @Test
    void doesNotScrubDatabaseWhenPrivateDocumentDeletionFails() {

        prepareEligibleTarget();
        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));

        UUID storageKey = UUID.randomUUID();
        AffiliationVerificationDocument document =
                new AffiliationVerificationDocument();
        document.setStorageKey(storageKey);
        document.setContentType("image/png");

        when(documentRepository
                .findAllDocumentsByVerificationOwnerForUpdate(targetId))
                .thenReturn(List.of(document));

        doThrow(new IllegalStateException("storage unavailable"))
                .when(documentStorageService)
                .delete(storageKey, "image/png");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        "Approved permanent account removal request"
                )
        );

        assertEquals(
                HttpStatus.SERVICE_UNAVAILABLE.value(),
                exception.getStatusCode().value()
        );
        assertEquals(AccountStatus.DEACTIVATED, target.getAccountStatus());
        verify(pseudonymizationRepository).findResearcherDisplayName(targetId);
        verifyNoInteractions(auditRepository);
    }

    @Test
    void exposesOnlyResearcherAccountLifecycleHistoryToActiveAdmin() {

        AccountLifecycleAuditEvent event = new AccountLifecycleAuditEvent();
        event.setActorUsernameSnapshot("platform_admin");
        event.setActionType(AccountLifecycleActionType.ACCOUNT_PSEUDONYMIZED);
        event.setPreviousStatus(AccountStatus.DEACTIVATED);
        event.setNewStatus(AccountStatus.DELETED);
        event.setReason("Approved permanent account removal request");
        event.setOccurredAt(DELETED_AT);

        when(lifecycleRepository.existsEligibleResearcherById(targetId))
                .thenReturn(true);
        when(auditRepository.findAllByTarget_IdOrderByOccurredAtDescIdDesc(
                targetId,
                PageRequest.of(0, 20)
        )).thenReturn(new PageImpl<>(List.of(event), PageRequest.of(0, 20), 1));

        AdminAccountLifecycleAuditHistoryResponse response =
                service.getAccountLifecycleAuditHistory(
                        adminId,
                        targetId,
                        0,
                        20
                );

        assertEquals(1, response.items().size());
        assertEquals("platform_admin", response.items().get(0).actorUsername());
        assertEquals(
                AccountLifecycleActionType.ACCOUNT_PSEUDONYMIZED,
                response.items().get(0).actionType()
        );
        assertEquals(1, response.totalElements());
        assertTrue(response.first());
        assertTrue(response.last());
    }

    @Test
    void rejectsInvalidAuditPagination() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getAccountLifecycleAuditHistory(
                        adminId,
                        targetId,
                        -1,
                        20
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(lifecycleRepository, never()).existsEligibleResearcherById(targetId);
        verifyNoInteractions(auditRepository);
    }

    private void prepareEligibleTarget() {

        when(lifecycleRepository.findEligibleResearcherForDeletionByIdForUpdate(
                targetId,
                List.of(
                        AccountStatus.ACTIVE,
                        AccountStatus.SUSPENDED,
                        AccountStatus.DEACTIVATED
                )
        )).thenReturn(Optional.of(target));

    }

    private void prepareActorAndDocumentLookup() {
        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));
        when(documentRepository
                .findAllDocumentsByVerificationOwnerForUpdate(targetId))
                .thenReturn(List.of());
    }
}
