
package com.researchconnect.service.impl;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAccountLifecycleServiceImplTest {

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
        target.setAccountStatus(AccountStatus.ACTIVE);
        target.setCredentialVersion(7L);
    }

    @Test
    void deactivatesEligibleAccountAndCreatesAuditEvent() {

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.ACTIVE
        )).thenReturn(Optional.of(target));

        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));

        String reason =
                "   Violation of platform participation policy   ";

        service.deactivateAccount(
                adminId,
                targetId,
                "DEACTIVATE",
                reason
        );

        assertEquals(
                AccountStatus.DEACTIVATED,
                target.getAccountStatus()
        );

        assertEquals(
                8L,
                target.getCredentialVersion()
        );

        ArgumentCaptor<AccountLifecycleAuditEvent> captor =
                ArgumentCaptor.forClass(
                        AccountLifecycleAuditEvent.class
                );

        verify(auditRepository).save(captor.capture());

        AccountLifecycleAuditEvent event = captor.getValue();

        assertEquals(admin, event.getActor());
        assertEquals(target, event.getTarget());

        assertEquals(
                "platform_admin",
                event.getActorUsernameSnapshot()
        );

        assertEquals(
                AccountLifecycleActionType.ACCOUNT_DEACTIVATED,
                event.getActionType()
        );

        assertEquals(
                AccountStatus.ACTIVE,
                event.getPreviousStatus()
        );

        assertEquals(
                AccountStatus.DEACTIVATED,
                event.getNewStatus()
        );

        assertEquals(
                "Violation of platform participation policy",
                event.getReason()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verify(lifecycleRepository)
                .findEligibleResearcherByIdForUpdate(
                        targetId,
                        AccountStatus.ACTIVE
                );

        verify(userRepository).findById(adminId);
    }

    @Test
    void rejectsInvalidConfirmationBeforeTargetLookup() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "deactivate",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsReasonShorterThanMinimumLength() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "DEACTIVATE",
                        "Too short"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsReasonLongerThanMaximumLength() {

        String longReason = "A".repeat(1001);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "DEACTIVATE",
                        longReason
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsUnauthorizedAdministratorBeforeTargetLookup() {

        doThrow(new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Administrator access is not permitted."
        )).when(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                exception.getStatusCode().value()
        );

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsIneligibleTargetWithoutCreatingAudit() {

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.ACTIVE
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND.value(),
                exception.getStatusCode().value()
        );

        verify(userRepository, never()).findById(adminId);

        verifyNoInteractions(auditRepository);
    }

    @Test
    void propagatesAuditPersistenceFailure() {

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.ACTIVE
        )).thenReturn(Optional.of(target));

        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));

        when(auditRepository.save(
                org.mockito.ArgumentMatchers
                        .any(AccountLifecycleAuditEvent.class)
        )).thenThrow(new IllegalStateException(
                "Audit persistence failed"
        ));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.deactivateAccount(
                        adminId,
                        targetId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                "Audit persistence failed",
                exception.getMessage()
        );

        verify(auditRepository).save(
                org.mockito.ArgumentMatchers
                        .any(AccountLifecycleAuditEvent.class)
        );
    }

    @Test
    void rejectsNullTargetId() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.deactivateAccount(
                        adminId,
                        null,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    // ==========================================
    // REACTIVATION TESTS
    // ==========================================

    @Test
    void reactivatesEligibleAccountAndCreatesAuditEvent() {

        target.setAccountStatus(AccountStatus.DEACTIVATED);
        target.setCredentialVersion(8L);

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.DEACTIVATED
        )).thenReturn(Optional.of(target));

        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));

        String reason =
                "   Temporary restriction has been reviewed   ";

        service.reactivateAccount(
                adminId,
                targetId,
                "REACTIVATE",
                reason
        );

        assertEquals(
                AccountStatus.ACTIVE,
                target.getAccountStatus()
        );

        assertEquals(
                9L,
                target.getCredentialVersion()
        );

        assertNull(target.getDeletedAt());

        ArgumentCaptor<AccountLifecycleAuditEvent> captor =
                ArgumentCaptor.forClass(
                        AccountLifecycleAuditEvent.class
                );

        verify(auditRepository).save(captor.capture());

        AccountLifecycleAuditEvent event = captor.getValue();

        assertEquals(admin, event.getActor());
        assertEquals(target, event.getTarget());

        assertEquals(
                AccountLifecycleActionType.ACCOUNT_REACTIVATED,
                event.getActionType()
        );

        assertEquals(
                AccountStatus.DEACTIVATED,
                event.getPreviousStatus()
        );

        assertEquals(
                AccountStatus.ACTIVE,
                event.getNewStatus()
        );

        assertEquals(
                "Temporary restriction has been reviewed",
                event.getReason()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);
    }

    @Test
    void rejectsInvalidReactivationConfirmationBeforeTargetLookup() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reactivateAccount(
                        adminId,
                        targetId,
                        "ACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verify(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsIneligibleAccountWithoutCreatingAudit() {

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.DEACTIVATED
        )).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reactivateAccount(
                        adminId,
                        targetId,
                        "REACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND.value(),
                exception.getStatusCode().value()
        );

        verifyNoInteractions(auditRepository);
        verify(userRepository, never()).findById(adminId);
    }

    @Test
    void rejectsUnauthorizedAdministratorBeforeTargetLookupDuringReactivation() {

        doThrow(new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Administrator access is not permitted."
        )).when(adminAuthorizationService)
                .requireActiveAdmin(adminId);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reactivateAccount(
                        adminId,
                        targetId,
                        "REACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                exception.getStatusCode().value()
        );

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void rejectsInvalidReactivationReasonBeforeTargetLookup() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.reactivateAccount(
                        adminId,
                        targetId,
                        "REACTIVATE",
                        "Short"
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST.value(),
                exception.getStatusCode().value()
        );

        verifyNoInteractions(lifecycleRepository);
        verifyNoInteractions(auditRepository);
        verifyNoInteractions(userRepository);
    }

    @Test
    void propagatesReactivationAuditPersistenceFailure() {

        target.setAccountStatus(AccountStatus.DEACTIVATED);
        target.setCredentialVersion(8L);

        when(lifecycleRepository.findEligibleResearcherByIdForUpdate(
                targetId,
                AccountStatus.DEACTIVATED
        )).thenReturn(Optional.of(target));

        when(userRepository.findById(adminId))
                .thenReturn(Optional.of(admin));

        when(auditRepository.save(
                org.mockito.ArgumentMatchers
                        .any(AccountLifecycleAuditEvent.class)
        )).thenThrow(new IllegalStateException(
                "Reactivation audit persistence failed"
        ));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> service.reactivateAccount(
                        adminId,
                        targetId,
                        "REACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                "Reactivation audit persistence failed",
                exception.getMessage()
        );
    }
}
