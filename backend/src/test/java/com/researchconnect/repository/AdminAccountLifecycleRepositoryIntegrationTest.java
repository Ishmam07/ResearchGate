package com.researchconnect.repository;

import com.researchconnect.enums.AccountStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminAccountLifecycleRepositoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAccountLifecycleRepository lifecycleRepository;

    private UUID adminId;
    private UUID studentId;
    private UUID facultyId;
    private UUID mixedStudentAdminId;
    private UUID deactivatedStudentId;
    private UUID unassignedUserId;

    private String emailPrefix;
    private String usernamePrefix;

    @BeforeEach
    void setUp() {
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Account lifecycle integration tests must never use the development database."
        );

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10);

        emailPrefix = "account-lifecycle-it-" + suffix + "-";
        usernamePrefix = "alct" + suffix;

        adminId = createUser("admin", AccountStatus.ACTIVE);
        grantRole(adminId, "ADMIN");

        studentId = createUser("student", AccountStatus.ACTIVE);
        grantRole(studentId, "STUDENT");

        facultyId = createUser("faculty", AccountStatus.ACTIVE);
        grantRole(facultyId, "FACULTY");

        mixedStudentAdminId = createUser(
                "mixed",
                AccountStatus.ACTIVE
        );
        grantRole(mixedStudentAdminId, "STUDENT");
        grantRole(mixedStudentAdminId, "ADMIN");

        deactivatedStudentId = createUser(
                "deactivated",
                AccountStatus.DEACTIVATED
        );
        grantRole(deactivatedStudentId, "STUDENT");

        unassignedUserId = createUser(
                "unassigned",
                AccountStatus.ACTIVE
        );
    }

    @Test
    void allowsEligibleStudentAndFacultyAccounts() {
        var student = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        studentId,
                        AccountStatus.ACTIVE
                );

        var faculty = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        facultyId,
                        AccountStatus.ACTIVE
                );

        assertTrue(student.isPresent());
        assertTrue(faculty.isPresent());

        assertEquals(studentId, student.orElseThrow().getId());
        assertEquals(facultyId, faculty.orElseThrow().getId());
    }

    @Test
    void excludesAdminAndMixedRoleAccounts() {
        var administrator = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        adminId,
                        AccountStatus.ACTIVE
                );

        var mixedRoleAccount = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        mixedStudentAdminId,
                        AccountStatus.ACTIVE
                );

        assertTrue(administrator.isEmpty());
        assertTrue(mixedRoleAccount.isEmpty());
    }

    @Test
    void excludesAccountsWithoutStudentOrFacultyRole() {
        var result = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        unassignedUserId,
                        AccountStatus.ACTIVE
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void requiresExpectedAccountStatusToMatch() {
        var activeAccountAsDeactivated = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        studentId,
                        AccountStatus.DEACTIVATED
                );

        var deactivatedAccountAsActive = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        deactivatedStudentId,
                        AccountStatus.ACTIVE
                );

        var deactivatedAccount = lifecycleRepository
                .findEligibleResearcherByIdForUpdate(
                        deactivatedStudentId,
                        AccountStatus.DEACTIVATED
                );

        assertTrue(activeAccountAsDeactivated.isEmpty());
        assertTrue(deactivatedAccountAsActive.isEmpty());

        assertTrue(deactivatedAccount.isPresent());

        assertEquals(
                deactivatedStudentId,
                deactivatedAccount.orElseThrow().getId()
        );
    }

    private UUID createUser(
            String suffix,
            AccountStatus status
    ) {
        UUID userId = UUID.randomUUID();

        jdbcTemplate.update(
                """
                INSERT INTO users (
                    id,
                    username,
                    email,
                    password_hash,
                    account_status,
                    email_verified_at,
                    credential_version,
                    version,
                    created_at,
                    updated_at
                )
                VALUES (
                    ?, ?, ?, ?, ?, CURRENT_TIMESTAMP,
                    0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                userId,
                usernamePrefix + suffix,
                emailPrefix + suffix + "@integration.researchgate.test",
                "not-a-real-login-hash-for-lifecycle-test",
                status.name()
        );

        return userId;
    }

    private void grantRole(UUID userId, String roleCode) {
        jdbcTemplate.update(
                """
                INSERT INTO user_roles (
                    user_id,
                    role_code,
                    granted_at
                )
                VALUES (?, ?, CURRENT_TIMESTAMP)
                """,
                userId,
                roleCode
        );
    }
}