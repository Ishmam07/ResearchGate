package com.researchconnect.repository;

import com.researchconnect.dto.AdminAdministratorDirectoryResponse;
import com.researchconnect.dto.AdminUserDirectoryResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.service.AdminUserDirectoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUserDirectoryRepositoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminUserDirectoryService adminUserDirectoryService;

    @Autowired
    private MockMvc mockMvc;

    private String emailPrefix;

    private String usernamePrefix;

    private UUID adminId;

    private UUID studentId;

    private UUID facultyId;

    private UUID mixedStudentAdminId;

    @BeforeEach
    void setUp() {
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );
        assertEquals(
                "researchconnect_test",
                databaseName,
                "Admin directory integration tests must never use the development database."
        );

        String suffix = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 10);
        emailPrefix = "admin-dir-it-" + suffix + "-";
        usernamePrefix = "adir" + suffix;

        adminId = createUser("admin", "ADMIN", AccountStatus.ACTIVE);
        studentId = createUser("student", "STUDENT", AccountStatus.ACTIVE);
        facultyId = createUser("faculty", "FACULTY", AccountStatus.ACTIVE);
        mixedStudentAdminId = createUser(
                "mixed",
                "STUDENT",
                AccountStatus.ACTIVE
        );
        grantRole(mixedStudentAdminId, "ADMIN", adminId);

        createProfile(studentId, "Directory Student", "CSE");
        createAffiliation(
                studentId,
                "STUDENT",
                "VERIFIED",
                "CSE",
                adminId
        );
        createProfile(facultyId, "Directory Faculty", "Computer Science");
        createAffiliation(
                facultyId,
                "FACULTY",
                "PENDING",
                "Computer Science",
                adminId
        );
    }

    @AfterEach
    void cleanUp() {
        if (emailPrefix != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE email LIKE ?",
                    emailPrefix + "%"
            );
        }
    }

    @Test
    void allDirectoryEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(
                        get("/api/v1/admin/users")
                                .param("accountType", "STUDENT")
                )
                .andExpect(status().is4xxClientError());

        mockMvc.perform(
                        get("/api/v1/admin/administrators")
                )
                .andExpect(status().is4xxClientError());
    }

    @Test
    void studentDirectoryDoesNotExposeAdminAccountsWithMixedRoles() {
        AdminUserDirectoryResponse response =
                adminUserDirectoryService.getResearcherDirectory(
                        adminId,
                        AccountType.STUDENT,
                        null,
                        null,
                        null,
                        0,
                        20
                );

        assertEquals(1, response.totalElements());
        assertEquals(studentId, response.items().get(0).userId());
        assertEquals("Directory Student", response.items().get(0).displayName());
        assertEquals(
                AffiliationVerificationStatus.VERIFIED,
                response.items().get(0).affiliationVerificationStatus()
        );
    }

    @Test
    void verificationStatusFilterReturnsOnlyMatchingFacultyAffiliations() {
        AdminUserDirectoryResponse verifiedFaculty =
                adminUserDirectoryService.getResearcherDirectory(
                        adminId,
                        AccountType.FACULTY,
                        null,
                        null,
                        AffiliationVerificationStatus.VERIFIED,
                        0,
                        20
                );

        AdminUserDirectoryResponse pendingFaculty =
                adminUserDirectoryService.getResearcherDirectory(
                        adminId,
                        AccountType.FACULTY,
                        null,
                        null,
                        AffiliationVerificationStatus.PENDING,
                        0,
                        20
                );

        assertEquals(0, verifiedFaculty.totalElements());
        assertEquals(1, pendingFaculty.totalElements());
        assertEquals(facultyId, pendingFaculty.items().get(0).userId());
    }

    @Test
    void administratorDirectoryIsSeparateFromResearcherDirectory() {
        AdminAdministratorDirectoryResponse response =
                adminUserDirectoryService.getAdministratorDirectory(
                        adminId,
                        usernamePrefix,
                        AccountStatus.ACTIVE,
                        0,
                        20
                );

        assertEquals(2, response.totalElements());
        assertEquals(2, response.items().size());
    }

    @Test
    void researcherDetailsEndpointDoesNotExposeMixedAdminAccount() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminUserDirectoryService.getResearcherDetails(
                        adminId,
                        mixedStudentAdminId
                )
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    private UUID createUser(
            String suffix,
            String roleCode,
            AccountStatus status
    ) {
        UUID userId = UUID.randomUUID();
        String username = usernamePrefix + suffix;
        String email = emailPrefix + suffix + "@integration.researchgate.test";

        jdbcTemplate.update(
                """
                INSERT INTO users (
                    id, username, email, password_hash, account_status,
                    email_verified_at, credential_version, version,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, 0, 0,
                          CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                userId,
                username,
                email,
                "not-a-real-login-hash-for-directory-test",
                status.name()
        );

        grantRole(userId, roleCode, null);
        return userId;
    }

    private void grantRole(UUID userId, String roleCode, UUID grantedBy) {
        jdbcTemplate.update(
                """
                INSERT INTO user_roles (user_id, role_code, granted_at, granted_by)
                VALUES (?, ?, CURRENT_TIMESTAMP, ?)
                """,
                userId,
                roleCode,
                grantedBy
        );
    }

    private void createProfile(
            UUID userId,
            String displayName,
            String biography
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO researcher_profiles (
                    user_id, display_name, biography, profile_visibility,
                    availability_timezone, version, created_at, updated_at
                ) VALUES (?, ?, ?, 'PRIVATE', 'Asia/Dhaka', 0,
                          CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                userId,
                displayName,
                biography
        );
    }

    private void createAffiliation(
            UUID userId,
            String affiliationType,
            String verificationStatus,
            String department,
            UUID verifierId
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO affiliations (
                    id, user_id, institution_code, institution_name,
                    department_name, program_name, affiliation_type,
                    verification_status, is_current, verified_at, verified_by,
                    submitted_at, version, created_at, updated_at
                ) VALUES (
                    ?, ?, 'DIU', 'Daffodil International University', ?, NULL, ?, ?, TRUE,
                    CASE WHEN ? = 'VERIFIED' THEN CURRENT_TIMESTAMP ELSE NULL END,
                    CASE WHEN ? = 'VERIFIED' THEN ? ELSE NULL END,
                    CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                UUID.randomUUID(),
                userId,
                department,
                affiliationType,
                verificationStatus,
                verificationStatus,
                verificationStatus,
                verifierId
        );
    }
}
