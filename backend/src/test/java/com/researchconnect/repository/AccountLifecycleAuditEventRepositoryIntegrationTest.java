package com.researchconnect.repository;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountLifecycleActionType;
import com.researchconnect.enums.AccountStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AccountLifecycleAuditEventRepositoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AccountLifecycleAuditEventRepository auditRepository;

    private UUID actorUserId;

    private UUID targetUserId;

    private String usernamePrefix;

    private String emailPrefix;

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

        String suffix = UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 10);

        usernamePrefix = "alcy" + suffix;
        emailPrefix = "lifecycle-it-" + suffix + "-";

        actorUserId = createUser("actor");
        targetUserId = createUser("target");
    }

    @Test
    void savesAuditEventAndLoadsActorAndTarget() {
        AccountLifecycleAuditEvent event =
                new AccountLifecycleAuditEvent();

        event.setActor(
                entityManager.getReference(User.class, actorUserId)
        );

        event.setTarget(
                entityManager.getReference(User.class, targetUserId)
        );

        event.setActorUsernameSnapshot(usernamePrefix + "actor");

        event.setActionType(
                AccountLifecycleActionType.ACCOUNT_DEACTIVATED
        );

        event.setPreviousStatus(AccountStatus.ACTIVE);
        event.setNewStatus(AccountStatus.DEACTIVATED);

        event.setReason(
                "Administrative test reason for deactivation"
        );

        AccountLifecycleAuditEvent savedEvent =
                auditRepository.save(event);

        entityManager.flush();

        Page<AccountLifecycleAuditEvent> result =
                auditRepository.findAllByTarget_IdOrderByOccurredAtDescIdDesc(
                        targetUserId,
                        PageRequest.of(0, 10)
                );

        assertEquals(1, result.getTotalElements());

        AccountLifecycleAuditEvent persistedEvent =
                result.getContent().get(0);

        assertEquals(
                savedEvent.getId(),
                persistedEvent.getId()
        );

        assertEquals(
                actorUserId,
                persistedEvent.getActor().getId()
        );

        assertEquals(
                targetUserId,
                persistedEvent.getTarget().getId()
        );

        assertEquals(
                AccountLifecycleActionType.ACCOUNT_DEACTIVATED,
                persistedEvent.getActionType()
        );

        assertEquals(
                AccountStatus.ACTIVE,
                persistedEvent.getPreviousStatus()
        );

        assertEquals(
                AccountStatus.DEACTIVATED,
                persistedEvent.getNewStatus()
        );

        assertNotNull(persistedEvent.getOccurredAt());
    }

    @Test
    void targetAndActorHistorySupportPaginationAndDescendingSorting() {
        UUID oldestId = UUID.fromString(
                "00000000-0000-0000-0000-000000000003"
        );

        UUID newerTieIdOne = UUID.fromString(
                "00000000-0000-0000-0000-000000000001"
        );

        UUID newerTieIdTwo = UUID.fromString(
                "00000000-0000-0000-0000-000000000002"
        );

        Instant olderTime = Instant.parse(
                "2026-01-01T10:00:00Z"
        );

        Instant newerTime = Instant.parse(
                "2026-01-02T10:00:00Z"
        );

        insertAuditEvent(oldestId, olderTime);
        insertAuditEvent(newerTieIdOne, newerTime);
        insertAuditEvent(newerTieIdTwo, newerTime);

        Page<AccountLifecycleAuditEvent> firstPage =
                auditRepository.findAllByTarget_IdOrderByOccurredAtDescIdDesc(
                        targetUserId,
                        PageRequest.of(0, 2)
                );

        assertEquals(3, firstPage.getTotalElements());
        assertEquals(2, firstPage.getContent().size());

        assertEquals(
                List.of(newerTieIdTwo, newerTieIdOne),
                firstPage.getContent()
                        .stream()
                        .map(AccountLifecycleAuditEvent::getId)
                        .toList()
        );

        Page<AccountLifecycleAuditEvent> secondPage =
                auditRepository.findAllByTarget_IdOrderByOccurredAtDescIdDesc(
                        targetUserId,
                        PageRequest.of(1, 2)
                );

        assertEquals(1, secondPage.getContent().size());

        assertEquals(
                oldestId,
                secondPage.getContent().get(0).getId()
        );

        Page<AccountLifecycleAuditEvent> actorHistory =
                auditRepository.findAllByActor_IdOrderByOccurredAtDescIdDesc(
                        actorUserId,
                        PageRequest.of(0, 10)
                );

        assertEquals(3, actorHistory.getTotalElements());
    }

    private UUID createUser(String suffix) {
        UUID userId = UUID.randomUUID();

        String username = usernamePrefix + suffix;

        String email = emailPrefix
                + suffix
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
                    ?, ?, ?, ?, 'ACTIVE',
                    CURRENT_TIMESTAMP, 0, 0,
                    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                userId,
                username,
                email,
                "not-a-real-login-hash-for-audit-test"
        );

        return userId;
    }

    private void insertAuditEvent(
            UUID eventId,
            Instant occurredAt
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO account_lifecycle_audit_events (
                    id,
                    actor_user_id,
                    target_user_id,
                    actor_username_snapshot,
                    action_type,
                    previous_status,
                    new_status,
                    reason,
                    occurred_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                eventId,
                actorUserId,
                targetUserId,
                usernamePrefix + "actor",
                AccountLifecycleActionType.ACCOUNT_DEACTIVATED.name(),
                AccountStatus.ACTIVE.name(),
                AccountStatus.DEACTIVATED.name(),
                "Administrative integration test reason",
                Timestamp.from(occurredAt)
        );
    }
}