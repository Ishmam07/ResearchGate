package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAdministratorDirectoryResponse;
import com.researchconnect.dto.AdminUserDetailsResponse;
import com.researchconnect.dto.AdminUserDirectoryResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.repository.AdminAdministratorDirectoryProjection;
import com.researchconnect.repository.AdminUserDirectoryRepository;
import com.researchconnect.repository.AdminUserDirectoryProjection;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.AdminAuthorizationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserDirectoryServiceImplTest {

    @Mock
    private AdminAuthorizationService adminAuthorizationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private AdminUserDirectoryRepository adminUserDirectoryRepository;

    @Mock
    private UserRoleRepository userRoleRepository;

    @Mock
    private ResearcherProfileRepository researcherProfileRepository;

    @Mock
    private AffiliationRepository affiliationRepository;

    @InjectMocks
    private AdminUserDirectoryServiceImpl service;

    private UUID adminId;

    @BeforeEach
    void setUp() {
        adminId = UUID.randomUUID();
    }

    @Test
    void studentDirectoryReturnsMappedItemsAndPreservesPagination() {
        AdminUserDirectoryProjection row =
                mock(AdminUserDirectoryProjection.class);
        UUID studentId = UUID.randomUUID();

        when(row.getUserId()).thenReturn(studentId);
        when(row.getUsername()).thenReturn("student_01");
        when(row.getEmail()).thenReturn("student01@diu.edu.bd");
        when(row.getDisplayName()).thenReturn("Student Researcher");
        when(row.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);
        when(row.getDepartmentName()).thenReturn("CSE");
        when(row.getProgramName()).thenReturn("BSc in CSE");
        when(row.getAffiliationVerificationStatus())
                .thenReturn(AffiliationVerificationStatus.VERIFIED);
        when(row.getEmailVerifiedAt())
                .thenReturn(Instant.parse("2026-11-01T10:00:00Z"));
        when(row.getRegisteredAt())
                .thenReturn(Instant.parse("2026-10-01T10:00:00Z"));
        when(row.getLastLoginAt())
                .thenReturn(Instant.parse("2026-11-27T10:00:00Z"));

        when(adminUserDirectoryRepository.findAdminUserDirectory(
                eq("STUDENT"),
                eq(AffiliationType.STUDENT),
                isNull(),
                isNull(),
                eq(""),
                eq(PageRequest.of(0, 20))
        )).thenReturn(new PageImpl<>(
                List.of(row),
                PageRequest.of(0, 20),
                41
        ));

        AdminUserDirectoryResponse response =
                service.getResearcherDirectory(
                        adminId,
                        AccountType.STUDENT,
                        "  ",
                        null,
                        null,
                        0,
                        20
                );

        assertEquals(AccountType.STUDENT, response.accountType());
        assertEquals(1, response.items().size());
        assertEquals(41, response.totalElements());
        assertEquals(3, response.totalPages());
        assertEquals("student_01", response.items().get(0).username());
        assertEquals("Student Researcher", response.items().get(0).displayName());
        assertEquals(
                AffiliationVerificationStatus.VERIFIED,
                response.items().get(0).affiliationVerificationStatus()
        );

        verify(adminAuthorizationService).requireActiveAdmin(adminId);
    }

    @Test
    void administratorDirectoryUsesSeparateRepositoryQuery() {
        AdminAdministratorDirectoryProjection row =
                mock(AdminAdministratorDirectoryProjection.class);
        UUID targetAdminId = UUID.randomUUID();

        when(row.getUserId()).thenReturn(targetAdminId);
        when(row.getUsername()).thenReturn("platform_admin");
        when(row.getEmail()).thenReturn("admin@diu.edu.bd");
        when(row.getDisplayName()).thenReturn(null);
        when(row.getAccountStatus()).thenReturn(AccountStatus.ACTIVE);
        when(row.getEmailVerifiedAt())
                .thenReturn(Instant.parse("2026-09-01T10:00:00Z"));
        when(row.getRegisteredAt())
                .thenReturn(Instant.parse("2026-08-01T10:00:00Z"));
        when(row.getLastLoginAt())
                .thenReturn(null);
        when(row.getAdminRoleGrantedAt())
                .thenReturn(Instant.parse("2026-08-01T10:05:00Z"));

        when(adminUserDirectoryRepository.findAdminAdministratorDirectory(
                eq(AccountStatus.ACTIVE),
                eq("platform"),
                eq(PageRequest.of(0, 10))
        )).thenReturn(new PageImpl<>(
                List.of(row),
                PageRequest.of(0, 10),
                1
        ));

        AdminAdministratorDirectoryResponse response =
                service.getAdministratorDirectory(
                        adminId,
                        " platform ",
                        AccountStatus.ACTIVE,
                        0,
                        10
                );

        assertEquals(1, response.totalElements());
        assertEquals("platform_admin", response.items().get(0).username());
        assertEquals("platform_admin", response.items().get(0).displayName());
        assertEquals(
                Instant.parse("2026-08-01T10:05:00Z"),
                response.items().get(0).adminRoleGrantedAt()
        );
    }

    @Test
    void researcherDetailsIncludeProfileAndAffiliationHistory() {
        UUID studentId = UUID.randomUUID();
        User student = new User();
        student.setId(studentId);
        student.setUsername("student_02");
        student.setEmail("student02@diu.edu.bd");
        student.setAccountStatus(AccountStatus.ACTIVE);
        student.setEmailVerifiedAt(Instant.parse("2026-11-01T10:00:00Z"));
        student.setCreatedAt(Instant.parse("2026-10-01T10:00:00Z"));
        student.setUpdatedAt(Instant.parse("2026-11-01T10:00:00Z"));
        student.setLastLoginAt(Instant.parse("2026-11-27T10:00:00Z"));

        Role studentRole = new Role();
        studentRole.setCode("STUDENT");
        UserRole studentRoleAssignment = new UserRole();
        studentRoleAssignment.setRole(studentRole);

        ResearcherProfile profile = new ResearcherProfile();
        profile.setUserId(studentId);
        profile.setDisplayName("Student Two");
        profile.setBiography("Research interests include AI.");
        profile.setProfileVisibility(ProfileVisibility.CAMPUS);
        profile.setUpdatedAt(Instant.parse("2026-11-02T10:00:00Z"));

        Affiliation affiliation = new Affiliation();
        affiliation.setId(UUID.randomUUID());
        affiliation.setInstitutionCode("DIU");
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("CSE");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(AffiliationType.STUDENT);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        affiliation.setCurrent(true);
        affiliation.setSubmittedAt(Instant.parse("2026-11-03T10:00:00Z"));

        when(userRepository.findById(studentId)).thenReturn(Optional.of(student));
        when(userRoleRepository.findAllByUser_Id(studentId))
                .thenReturn(List.of(studentRoleAssignment));
        when(researcherProfileRepository.findById(studentId))
                .thenReturn(Optional.of(profile));
        when(affiliationRepository.findAllByUser_IdOrderByCreatedAtDesc(studentId))
                .thenReturn(List.of(affiliation));

        AdminUserDetailsResponse response =
                service.getResearcherDetails(adminId, studentId);

        assertEquals(studentId, response.userId());
        assertEquals(List.of("STUDENT"), response.roles());
        assertEquals("Student Two", response.profile().displayName());
        assertEquals(ProfileVisibility.CAMPUS, response.profile().visibility());
        assertEquals(1, response.affiliations().size());
        assertEquals(
                AffiliationVerificationStatus.PENDING,
                response.affiliations().get(0).verificationStatus()
        );
    }

    @Test
    void researcherDetailsHideAdminAccountsEvenIfTheyAlsoHaveStudentRole() {
        UUID mixedRoleUserId = UUID.randomUUID();
        User mixedRoleUser = new User();
        mixedRoleUser.setId(mixedRoleUserId);

        Role studentRole = new Role();
        studentRole.setCode("STUDENT");
        Role adminRole = new Role();
        adminRole.setCode("ADMIN");

        UserRole studentAssignment = new UserRole();
        studentAssignment.setRole(studentRole);
        UserRole adminAssignment = new UserRole();
        adminAssignment.setRole(adminRole);

        when(userRepository.findById(mixedRoleUserId))
                .thenReturn(Optional.of(mixedRoleUser));
        when(userRoleRepository.findAllByUser_Id(mixedRoleUserId))
                .thenReturn(List.of(studentAssignment, adminAssignment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getResearcherDetails(adminId, mixedRoleUserId)
        );

        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());
        verify(researcherProfileRepository, never()).findById(mixedRoleUserId);
        verify(affiliationRepository, never())
                .findAllByUser_IdOrderByCreatedAtDesc(mixedRoleUserId);
    }

    @Test
    void invalidPaginationIsRejectedBeforeQueryExecution() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.getResearcherDirectory(
                        adminId,
                        AccountType.FACULTY,
                        null,
                        null,
                        null,
                        0,
                        101
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(adminAuthorizationService).requireActiveAdmin(adminId);
        verify(adminUserDirectoryRepository, never()).findAdminUserDirectory(
                eq("FACULTY"),
                eq(AffiliationType.FACULTY),
                isNull(),
                isNull(),
                isNull(),
                eq(PageRequest.of(0, 101))
        );
    }
}
