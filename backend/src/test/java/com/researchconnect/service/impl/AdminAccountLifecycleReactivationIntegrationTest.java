
package com.researchconnect.service.impl;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.AccountLifecycleAuditEventRepository;
import com.researchconnect.service.AdminAccountLifecycleService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
class AdminAccountLifecycleReactivationIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAccountLifecycleService lifecycleService;

    @MockitoSpyBean
    private AccountLifecycleAuditEventRepository auditRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private UUID adminId;
    private String adminUsername;

    private String emailPrefix;
    private String usernamePrefix;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Account lifecycle tests must never use the development database."
        );

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10);

        emailPrefix = "account-reactivation-it-" + suffix + "-";
        usernamePrefix = "alcr" + suffix;

        TestAccount admin = createUser(
                "admin",
                "ADMIN",
                AccountStatus.ACTIVE,
                0L
        );

        adminId = admin.userId();
        adminUsername = admin.username();
    }

    @AfterEach
    void cleanUp() {

        // Audit records must be deleted before referenced test users.

        for (UUID userId : createdUserIds) {

            jdbcTemplate.update(
                    """
                    DELETE FROM account_lifecycle_audit_events
                    WHERE actor_user_id = ?
                       OR target_user_id = ?
                    """,
                    userId,
                    userId
            );
        }

        for (UUID userId : createdUserIds) {

            jdbcTemplate.update(
                    "DELETE FROM users WHERE id = ?",
                    userId
            );
        }

        createdUserIds.clear();
    }

    // ==========================================
    // TEST 1: SUCCESSFUL STUDENT REACTIVATION
    // ==========================================

    @Test
    void successfullyReactivatesStudentAndPersistsAudit() {

        TestAccount student = createUser(
                "student",
                "STUDENT",
                AccountStatus.DEACTIVATED,
                4L
        );

        String reason =
                "Temporary restriction has been reviewed and cleared";

        lifecycleService.reactivateAccount(
                adminId,
                student.userId(),
                "REACTIVATE",
                reason
        );

        Map<String, Object> userState =
                getUserState(student.userId());

        assertEquals(
                "ACTIVE",
                userState.get("account_status")
        );

        assertEquals(
                5L,
                ((Number) userState.get("credential_version")).longValue()
        );

        assertEquals(
                1L,
                ((Number) userState.get("version")).longValue()
        );

        assertNull(userState.get("deleted_at"));

        assertEquals(
                1L,
                getAuditCount(student.userId())
        );

        Map<String, Object> auditEvent =
                jdbcTemplate.queryForMap(
                        """
                        SELECT
                            actor_user_id,
                            target_user_id,
                            actor_username_snapshot,
                            action_type,
                            previous_status,
                            new_status,
                            reason,
                            occurred_at
                        FROM account_lifecycle_audit_events
                        WHERE target_user_id = ?
                        """,
                        student.userId()
                );

        assertEquals(
                adminId,
                auditEvent.get("actor_user_id")
        );

        assertEquals(
                student.userId(),
                auditEvent.get("target_user_id")
        );

        assertEquals(
                adminUsername,
                auditEvent.get("actor_username_snapshot")
        );

        assertEquals(
                "ACCOUNT_REACTIVATED",
                auditEvent.get("action_type")
        );

        assertEquals(
                "DEACTIVATED",
                auditEvent.get("previous_status")
        );

        assertEquals(
                "ACTIVE",
                auditEvent.get("new_status")
        );

        assertEquals(
                reason,
                auditEvent.get("reason")
        );

        assertNotNull(auditEvent.get("occurred_at"));
    }

    // ==========================================
    // TEST 2: SUCCESSFUL FACULTY REACTIVATION
    // ==========================================

    @Test
    void successfullyReactivatesFacultyAccount() {

        TestAccount faculty = createUser(
                "faculty",
                "FACULTY",
                AccountStatus.DEACTIVATED,
                2L
        );

        lifecycleService.reactivateAccount(
                adminId,
                faculty.userId(),
                "REACTIVATE",
                "Faculty account eligibility has been reviewed"
        );

        Map<String, Object> userState =
                getUserState(faculty.userId());

        assertEquals(
                "ACTIVE",
                userState.get("account_status")
        );

        assertEquals(
                3L,
                ((Number) userState.get("credential_version")).longValue()
        );

        assertEquals(
                1L,
                getAuditCount(faculty.userId())
        );
    }

    // ==========================================
    // TEST 3: ACTIVE ACCOUNT CANNOT BE REACTIVATED
    // ==========================================

    @Test
    void rejectsAlreadyActiveAccount() {

        TestAccount student = createUser(
                "active-student",
                "STUDENT",
                AccountStatus.ACTIVE,
                0L
        );

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.reactivateAccount(
                        adminId,
                        student.userId(),
                        "REACTIVATE",
                        "Valid administrative reactivation reason"
                )
        );

        assertAccountUnchanged(
                student.userId(),
                "ACTIVE",
                0L
        );

        assertEquals(
                0L,
                getAuditCount(student.userId())
        );
    }

    // ==========================================
    // TEST 4: SUSPENDED ACCOUNT CANNOT BE REACTIVATED
    // ==========================================

    @Test
    void rejectsSuspendedAccount() {

        TestAccount student = createUser(
                "suspended-student",
                "STUDENT",
                AccountStatus.SUSPENDED,
                3L
        );

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.reactivateAccount(
                        adminId,
                        student.userId(),
                        "REACTIVATE",
                        "Valid administrative reactivation reason"
                )
        );

        assertAccountUnchanged(
                student.userId(),
                "SUSPENDED",
                3L
        );

        assertEquals(
                0L,
                getAuditCount(student.userId())
        );
    }

    // ==========================================
    // TEST 5: MIXED ROLE ADMIN CANNOT BE REACTIVATED
    // ==========================================

    @Test
    void rejectsMixedRoleAdminAccount() {

        TestAccount mixedRoleAccount = createUser(
                "mixed-role",
                "STUDENT",
                AccountStatus.DEACTIVATED,
                2L
        );

        grantRole(mixedRoleAccount.userId(), "ADMIN");

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.reactivateAccount(
                        adminId,
                        mixedRoleAccount.userId(),
                        "REACTIVATE",
                        "Valid administrative reactivation reason"
                )
        );

        assertAccountUnchanged(
                mixedRoleAccount.userId(),
                "DEACTIVATED",
                2L
        );

        assertEquals(
                0L,
                getAuditCount(mixedRoleAccount.userId())
        );
    }

    // ==========================================
    // TEST 6: INACTIVE ADMIN CANNOT REACTIVATE
    // ==========================================

    @Test
    void rejectsInactiveAdministrator() {

        jdbcTemplate.update(
                """
                UPDATE users
                SET account_status = 'DEACTIVATED'
                WHERE id = ?
                """,
                adminId
        );

        TestAccount student = createUser(
                "student",
                "STUDENT",
                AccountStatus.DEACTIVATED,
                4L
        );

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.reactivateAccount(
                        adminId,
                        student.userId(),
                        "REACTIVATE",
                        "Valid administrative reactivation reason"
                )
        );

        assertAccountUnchanged(
                student.userId(),
                "DEACTIVATED",
                4L
        );

        assertEquals(
                0L,
                getAuditCount(student.userId())
        );
    }

    // ==========================================
    // TEST 7: AUDIT FAILURE ROLLS BACK REACTIVATION
    // ==========================================

    @Test
    void rollsBackReactivationWhenAuditPersistenceFails() {

        TestAccount student = createUser(
                "rollback-student",
                "STUDENT",
                AccountStatus.DEACTIVATED,
                6L
        );

        doAnswer(invocation -> {

            // Force the pending account update to PostgreSQL.
            // The transaction has not committed yet.

            entityManager.flush();

            throw new IllegalStateException(
                    "Simulated reactivation audit persistence failure"
            );

        }).when(auditRepository)
                .save(any(AccountLifecycleAuditEvent.class));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> lifecycleService.reactivateAccount(
                        adminId,
                        student.userId(),
                        "REACTIVATE",
                        "Valid administrative reactivation reason"
                )
        );

        assertEquals(
                "Simulated reactivation audit persistence failure",
                exception.getMessage()
        );

        // Verify PostgreSQL transaction rollback.

        assertAccountUnchanged(
                student.userId(),
                "DEACTIVATED",
                6L
        );

        assertEquals(
                0L,
                getAuditCount(student.userId())
        );
    }

    // ==========================================
    // TEST DATA CREATION
    // ==========================================

    private TestAccount createUser(
            String purpose,
            String roleCode,
            AccountStatus accountStatus,
            long credentialVersion
    ) {

        UUID userId = UUID.randomUUID();

        String username = usernamePrefix + purpose;

        String email = emailPrefix
                + purpose
                + "@integration.researchgate.test";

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
                    ?, ?, ?, ?, ?,
                    CURRENT_TIMESTAMP,
                    ?, 0,
                    CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP
                )
                """,
                userId,
                username,
                email,
                "not-a-real-login-hash-for-reactivation-test",
                accountStatus.name(),
                credentialVersion
        );

        createdUserIds.add(userId);

        grantRole(userId, roleCode);

        return new TestAccount(userId, username);
    }

    // ==========================================
    // ROLE ASSIGNMENT
    // ==========================================

    private void grantRole(
            UUID userId,
            String roleCode
    ) {

        jdbcTemplate.update(
                """
                INSERT INTO user_roles (
                    user_id,
                    role_code,
                    granted_at,
                    granted_by
                )
                VALUES (?, ?, CURRENT_TIMESTAMP, ?)
                """,
                userId,
                roleCode,
                null
        );
    }

    // ==========================================
    // DATABASE HELPERS
    // ==========================================

    private Map<String, Object> getUserState(UUID userId) {

        return jdbcTemplate.queryForMap(
                """
                SELECT
                    account_status,
                    credential_version,
                    version,
                    deleted_at
                FROM users
                WHERE id = ?
                """,
                userId
        );
    }

    private long getAuditCount(UUID userId) {

        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM account_lifecycle_audit_events
                WHERE target_user_id = ?
                """,
                Long.class,
                userId
        );

        return count == null ? 0L : count;
    }

    private void assertAccountUnchanged(
            UUID userId,
            String expectedStatus,
            long expectedCredentialVersion
    ) {

        Map<String, Object> state = getUserState(userId);

        assertEquals(
                expectedStatus,
                state.get("account_status")
        );

        assertEquals(
                expectedCredentialVersion,
                ((Number) state.get("credential_version")).longValue()
        );

        assertNull(state.get("deleted_at"));
    }

    // ==========================================
    // TEST DATA RECORD
    // ==========================================

    private record TestAccount(
            UUID userId,
            String username
    ) {
    }
}
