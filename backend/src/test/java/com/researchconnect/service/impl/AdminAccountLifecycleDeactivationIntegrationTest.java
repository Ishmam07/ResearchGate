package com.researchconnect.service.impl;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@ActiveProfiles("test")
class AdminAccountLifecycleDeactivationIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAccountLifecycleService lifecycleService;

    @MockitoSpyBean
    private AccountLifecycleAuditEventRepository auditRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private UUID adminId;

    private UUID targetUserId;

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

        emailPrefix = "account-lifecycle-it-" + suffix + "-";
        usernamePrefix = "alci" + suffix;

        adminId = createUser("admin", "ADMIN");
        targetUserId = createUser("student", "STUDENT");
    }

    @AfterEach
    void cleanUp() {

        // Audit references use ON DELETE RESTRICT.
        // Remove test audit records before deleting users.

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

        // User-role references are removed through ON DELETE CASCADE.

        for (UUID userId : createdUserIds) {

            jdbcTemplate.update(
                    "DELETE FROM users WHERE id = ?",
                    userId
            );
        }

        createdUserIds.clear();
    }

    @Test
    void successfullyDeactivatesStudentAndPersistsAudit() {

        String reason =
                "Repeated violation of platform participation policy";

        lifecycleService.deactivateAccount(
                adminId,
                targetUserId,
                "DEACTIVATE",
                reason
        );

        Map<String, Object> userState =
                getUserState(targetUserId);

        assertEquals(
                "DEACTIVATED",
                userState.get("account_status")
        );

        assertEquals(
                1L,
                ((Number) userState.get("credential_version")).longValue()
        );

        assertNull(userState.get("deleted_at"));

        assertEquals(
                1L,
                getAuditCount(targetUserId)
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
                        targetUserId
                );

        assertEquals(adminId, auditEvent.get("actor_user_id"));
        assertEquals(targetUserId, auditEvent.get("target_user_id"));

        assertEquals(
                usernamePrefix + "admin",
                auditEvent.get("actor_username_snapshot")
        );

        assertEquals(
                "ACCOUNT_DEACTIVATED",
                auditEvent.get("action_type")
        );

        assertEquals(
                "ACTIVE",
                auditEvent.get("previous_status")
        );

        assertEquals(
                "DEACTIVATED",
                auditEvent.get("new_status")
        );

        assertEquals(reason, auditEvent.get("reason"));

        assertNotNull(auditEvent.get("occurred_at"));
    }

    @Test
    void rejectsMixedRoleAdminTargetWithoutChangingAccount() {

        // The target already has STUDENT.
        // Add ADMIN to make it a mixed-role account.

        grantRole(targetUserId, "ADMIN");

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.deactivateAccount(
                        adminId,
                        targetUserId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertTargetRemainsActive();

        assertEquals(
                0L,
                getAuditCount(targetUserId)
        );
    }

    @Test
    void rejectsInactiveAdministratorWithoutChangingTarget() {

        jdbcTemplate.update(
                """
                UPDATE users
                SET account_status = 'DEACTIVATED'
                WHERE id = ?
                """,
                adminId
        );

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.deactivateAccount(
                        adminId,
                        targetUserId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertTargetRemainsActive();

        assertEquals(
                0L,
                getAuditCount(targetUserId)
        );
    }

    @Test
    void rollsBackAccountUpdateWhenAuditPersistenceFails() {

        doAnswer(invocation -> {

            // Force pending JPA updates to reach PostgreSQL
            // before simulating audit persistence failure.

            entityManager.flush();

            throw new IllegalStateException(
                    "Simulated audit persistence failure"
            );

        }).when(auditRepository)
                .save(any(AccountLifecycleAuditEvent.class));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> lifecycleService.deactivateAccount(
                        adminId,
                        targetUserId,
                        "DEACTIVATE",
                        "Valid administrative reason"
                )
        );

        assertEquals(
                "Simulated audit persistence failure",
                exception.getMessage()
        );

        // The transaction must roll back the earlier database update.

        assertTargetRemainsActive();

        assertEquals(
                0L,
                getAuditCount(targetUserId)
        );
    }

    private UUID createUser(
            String purpose,
            String roleCode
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
                    ?, ?, ?, ?, 'ACTIVE',
                    CURRENT_TIMESTAMP, 0, 0,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                userId,
                usernamePrefix + purpose,
                emailPrefix + purpose
                        + "@integration.researchgate.test",
                "not-a-real-login-hash-for-lifecycle-test"
        );

        createdUserIds.add(userId);

        grantRole(userId, roleCode);

        return userId;
    }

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

    private void assertTargetRemainsActive() {

        Map<String, Object> userState =
                getUserState(targetUserId);

        assertEquals(
                "ACTIVE",
                userState.get("account_status")
        );

        assertEquals(
                0L,
                ((Number) userState.get("credential_version")).longValue()
        );

        assertEquals(
                0L,
                ((Number) userState.get("version")).longValue()
        );

        assertNull(userState.get("deleted_at"));
    }
}