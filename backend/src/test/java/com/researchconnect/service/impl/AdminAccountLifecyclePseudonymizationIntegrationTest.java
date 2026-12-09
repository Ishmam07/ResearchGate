package com.researchconnect.service.impl;

import com.researchconnect.entity.AccountLifecycleAuditEvent;
import com.researchconnect.service.AdminAccountLifecycleService;
import com.researchconnect.service.RateLimitDigestService;
import com.researchconnect.enums.RateLimitBucketType;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
class AdminAccountLifecyclePseudonymizationIntegrationTest {

    private static final String PASSWORD_HASH =
            "not-a-real-login-hash-for-pseudonymization-test";

    private static final String DELETION_REASON =
            "Approved permanent account removal request";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAccountLifecycleService lifecycleService;

    @Autowired
    private RateLimitDigestService rateLimitDigestService;

    @MockitoSpyBean
    private PrivateVerificationDocumentStorageService storageService;

    @MockitoSpyBean
    private com.researchconnect.repository.AccountLifecycleAuditEventRepository auditRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private UUID adminId;
    private UUID targetId;
    private UUID affiliationId;
    private UUID adminAffiliationId;
    private UUID applicationOpportunityId;
    private UUID applicationRoleId;
    private UUID applicationId;
    private UUID verificationRecordId;
    private UUID pendingVerificationRecordId;
    private UUID documentId;
    private UUID storageKey;
    private UUID previouslyDeletedDocumentId;
    private UUID previouslyDeletedStorageKey;
    private UUID signupChallengeId;
    private UUID passwordResetChallengeId;
    private UUID researchProjectId;
    private UUID researchProjectMilestoneId;
    private UUID researchProjectInvitationId;
    private UUID researchProjectMemberId;
    private UUID researchProjectResponsibilityId;
    private UUID researchProjectTaskId;

    private String adminUsername;
    private String targetUsername;
    private String targetEmail;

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
                "Account pseudonymization tests must never use the development database."
        );

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10);

        adminUsername = "deladmin" + suffix;
        targetUsername = "delstudent" + suffix;
        targetEmail = "lifecycle-delete-" + suffix
                + "@integration.researchgate.test";

        adminId = createUser(adminUsername,
                "admin-" + suffix + "@integration.researchgate.test",
                "ADMIN",
                "ACTIVE",
                0L);

        targetId = createUser(
                targetUsername,
                targetEmail,
                "STUDENT",
                "DEACTIVATED",
                3L
        );

        affiliationId = UUID.randomUUID();
        verificationRecordId = UUID.randomUUID();
        pendingVerificationRecordId = UUID.randomUUID();
        documentId = UUID.randomUUID();
        storageKey = UUID.randomUUID();
        signupChallengeId = UUID.randomUUID();
        passwordResetChallengeId = UUID.randomUUID();

        createAcademicAndVerificationHistory();
        createEmailAuthenticationArtifacts();
        createRateLimitArtifacts();
        createPendingNotification();
        createPreviousLifecycleAuditEvent();
    }

    @AfterEach
    void cleanUp() {

        // Lifecycle and affiliation audit tables reference users/documents.
        for (UUID userId : createdUserIds) {
            jdbcTemplate.update(
                    "DELETE FROM account_lifecycle_audit_events WHERE actor_user_id = ? OR target_user_id = ?",
                    userId,
                    userId
            );
            jdbcTemplate.update(
                    "DELETE FROM affiliation_verification_audit_events WHERE actor_user_id = ?",
                    userId
            );
        }

        if (documentId != null) {
            jdbcTemplate.update(
                    "DELETE FROM affiliation_verification_audit_events WHERE document_id = ?",
                    documentId
            );
        }

        if (verificationRecordId != null) {
            jdbcTemplate.update(
                    "DELETE FROM affiliation_verification_email_outbox WHERE verification_record_id = ?",
                    verificationRecordId
            );
            jdbcTemplate.update(
                    "DELETE FROM verification_documents WHERE verification_record_id IN (?, ?)",
                    verificationRecordId,
                    pendingVerificationRecordId
            );
            jdbcTemplate.update(
                    "DELETE FROM verification_records WHERE id IN (?, ?)",
                    verificationRecordId,
                    pendingVerificationRecordId
            );
        }
        cleanupRateLimitArtifacts();

        if (signupChallengeId != null && passwordResetChallengeId != null) {
            jdbcTemplate.update(
                    "DELETE FROM password_reset_tokens WHERE challenge_id IN (?, ?)",
                    signupChallengeId,
                    passwordResetChallengeId
            );
            jdbcTemplate.update(
                    "DELETE FROM signup_tokens WHERE challenge_id IN (?, ?)",
                    signupChallengeId,
                    passwordResetChallengeId
            );
            jdbcTemplate.update(
                    "DELETE FROM email_otp_challenges WHERE id IN (?, ?)",
                    signupChallengeId,
                    passwordResetChallengeId
            );
        }

        if (applicationId != null) {
            jdbcTemplate.update(
                    "DELETE FROM opportunity_applications WHERE id = ?",
                    applicationId
            );
        }
        if (applicationRoleId != null) {
            jdbcTemplate.update(
                    "DELETE FROM opportunity_roles WHERE id = ?",
                    applicationRoleId
            );
        }
        if (applicationOpportunityId != null) {
            jdbcTemplate.update(
                    "DELETE FROM research_opportunities WHERE id = ?",
                    applicationOpportunityId
            );
        }

        if (researchProjectId != null) {
            jdbcTemplate.update("DELETE FROM research_project_task_events WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_contribution_events WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_agreement_acknowledgement_events WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_working_agreement_acknowledgements WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_contributions WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_tasks WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_responsibility_events WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_responsibilities WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update("DELETE FROM research_project_working_agreements WHERE project_id = ?", researchProjectId);
            jdbcTemplate.update(
                    "DELETE FROM research_project_members WHERE project_id = ?",
                    researchProjectId
            );
            jdbcTemplate.update(
                    "DELETE FROM research_project_invitations WHERE project_id = ?",
                    researchProjectId
            );
            jdbcTemplate.update(
                    "DELETE FROM research_project_milestones WHERE project_id = ?",
                    researchProjectId
            );

            jdbcTemplate.update(
                    "DELETE FROM research_projects WHERE id = ?",
                    researchProjectId
            );
        }

        if (adminAffiliationId != null) {
            jdbcTemplate.update(
                    "DELETE FROM affiliations WHERE id = ?",
                    adminAffiliationId
            );
        }
        if (affiliationId != null) {
            jdbcTemplate.update(
                    "DELETE FROM affiliations WHERE id = ?",
                    affiliationId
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


    @Test
    void pseudonymizesResearchProjectAndMilestoneContentWhileRetainingHistory() {

        researchProjectId = UUID.randomUUID();
        researchProjectMilestoneId = UUID.randomUUID();

        jdbcTemplate.update(
                """
                INSERT INTO research_projects (
                    id,
                    owner_user_id,
                    owner_affiliation_id,
                    title,
                    research_goal,
                    research_area,
                    project_stage,
                    status,
                    activated_at,
                    version,
                    created_at,
                    updated_at
                )
                VALUES (
                    ?, ?, ?,
                    'AI-Based Plastic Defect Detection',
                    'Identify industrial defects using private production images.',
                    'Computer Vision and Manufacturing',
                    'EXPERIMENTATION',
                    'ACTIVE',
                    CURRENT_TIMESTAMP,
                    0,
                    CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP
                )
                """,
                researchProjectId,
                targetId,
                affiliationId
        );

        researchProjectInvitationId = UUID.randomUUID();
        researchProjectMemberId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO research_project_invitations (
                    id, project_id, inviter_user_id, invitee_user_id,
                    invitee_affiliation_id, invitation_message, status,
                    sent_at, responded_at, version, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'Accepted project invitation content',
                        'ACCEPTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                researchProjectInvitationId,
                researchProjectId,
                targetId,
                adminId,
                adminAffiliationId
        );

        jdbcTemplate.update(
                """
                INSERT INTO research_project_members (
                    id, project_id, member_user_id, member_affiliation_id,
                    invitation_id, status, joined_at, removed_at, version,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, NULL, 0,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                researchProjectMemberId,
                researchProjectId,
                adminId,
                adminAffiliationId,
                researchProjectInvitationId
        );

        jdbcTemplate.update(
                """
                INSERT INTO research_project_milestones (
                    id,
                    project_id,
                    title,
                    description,
                    status,
                    display_order,
                    version,
                    created_at,
                    updated_at
                )
                VALUES (
                    ?, ?,
                    'Collect industrial defect images',
                    'Collect 500 private production images from the factory.',
                    'IN_PROGRESS',
                    0,
                    0,
                    CURRENT_TIMESTAMP,
                    CURRENT_TIMESTAMP
                )
                """,
                researchProjectMilestoneId,
                researchProjectId
        );

        researchProjectResponsibilityId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO research_project_responsibilities (
                    id, project_id, assigned_to_user_id, created_by_user_id,
                    title, description, category, status, accepted_at,
                    version, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 'Private research responsibility',
                          'Private responsibility detail.', 'METHODOLOGY', 'IN_PROGRESS',
                          CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                researchProjectResponsibilityId, researchProjectId, targetId, targetId
        );

        researchProjectTaskId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO research_project_tasks (
                    id, project_id, responsibility_id, milestone_id,
                    assignee_user_id, created_by_user_id, title, description,
                    priority, status, blocked_reason, due_date, version,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, 'Private research task',
                          'Private task detail.', 'HIGH', 'BLOCKED',
                          'Waiting on private participant data.', CURRENT_DATE + 5,
                          0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                researchProjectTaskId, researchProjectId, researchProjectResponsibilityId,
                researchProjectMilestoneId, adminId, targetId
        );

        Timestamp originalProjectCreatedAt =
                jdbcTemplate.queryForObject(
                        "SELECT created_at FROM research_projects WHERE id = ?",
                        Timestamp.class,
                        researchProjectId
                );

        Timestamp originalActivatedAt =
                jdbcTemplate.queryForObject(
                        "SELECT activated_at FROM research_projects WHERE id = ?",
                        Timestamp.class,
                        researchProjectId
                );

        Timestamp originalMilestoneCreatedAt =
                jdbcTemplate.queryForObject(
                        """
                        SELECT created_at
                        FROM research_project_milestones
                        WHERE id = ?
                        """,
                        Timestamp.class,
                        researchProjectMilestoneId
                );

        // Execute the real account pseudonymization workflow.
        lifecycleService.pseudonymizeAccount(
                adminId,
                targetId,
                "DELETE",
                DELETION_REASON
        );

        // Verify project content has been redacted.
        Map<String, Object> project = jdbcTemplate.queryForMap(
                """
                SELECT id, owner_user_id, owner_affiliation_id,
                       title, research_goal, research_area,
                       status, activated_at, created_at, version
                FROM research_projects
                WHERE id = ?
                """,
                researchProjectId
        );

        assertEquals(researchProjectId, project.get("id"));
        assertEquals(targetId, project.get("owner_user_id"));
        assertEquals(affiliationId, project.get("owner_affiliation_id"));

        assertEquals(
                "Research project content redacted after account pseudonymization.",
                project.get("title")
        );
        assertNull(project.get("research_goal"));
        assertNull(project.get("research_area"));

        // Project lifecycle history must remain unchanged.
        assertEquals("ACTIVE", project.get("status"));
        assertEquals(originalActivatedAt, project.get("activated_at"));
        assertEquals(originalProjectCreatedAt, project.get("created_at"));
        assertEquals(
                1L,
                ((Number) project.get("version")).longValue()
        );

        // Verify milestone content has been redacted.
        Map<String, Object> milestone = jdbcTemplate.queryForMap(
                """
                SELECT id, project_id, title, description,
                       status, completed_at, created_at, version
                FROM research_project_milestones
                WHERE id = ?
                """,
                researchProjectMilestoneId
        );

        assertEquals(
                researchProjectMilestoneId,
                milestone.get("id")
        );
        assertEquals(
                researchProjectId,
                milestone.get("project_id")
        );

        assertEquals(
                "Milestone content redacted after account pseudonymization.",
                milestone.get("title")
        );
        assertNull(milestone.get("description"));

        // Milestone status and historical data must remain intact.
        assertEquals("IN_PROGRESS", milestone.get("status"));
        assertNull(milestone.get("completed_at"));
        assertEquals(
                originalMilestoneCreatedAt,
                milestone.get("created_at")
        );
        assertEquals(
                1L,
                ((Number) milestone.get("version")).longValue()
        );

        Map<String, Object> projectInvitation = jdbcTemplate.queryForMap(
                """
                SELECT invitation_message, status, responded_at, version
                FROM research_project_invitations
                WHERE id = ?
                """,
                researchProjectInvitationId
        );
        assertEquals(
                "Project invitation content redacted after account pseudonymization.",
                projectInvitation.get("invitation_message")
        );
        assertEquals("ACCEPTED", projectInvitation.get("status"));
        assertNotNull(projectInvitation.get("responded_at"));
        assertEquals(1L, ((Number) projectInvitation.get("version")).longValue());

        Map<String, Object> projectMember = jdbcTemplate.queryForMap(
                """
                SELECT status, removed_at, version
                FROM research_project_members
                WHERE id = ?
                """,
                researchProjectMemberId
        );
        // A team must not retain read access after its Project owner is pseudonymized.
        assertEquals("REMOVED", projectMember.get("status"));
        assertNotNull(projectMember.get("removed_at"));
        assertEquals(1L, ((Number) projectMember.get("version")).longValue());

        Map<String, Object> pseudonymizedResponsibility = jdbcTemplate.queryForMap(
                "SELECT status, cancelled_at, title, description FROM research_project_responsibilities WHERE id = ?",
                researchProjectResponsibilityId
        );
        assertEquals("CANCELLED", pseudonymizedResponsibility.get("status"));
        assertNotNull(pseudonymizedResponsibility.get("cancelled_at"));
        assertEquals("Responsibility content redacted after account pseudonymization.", pseudonymizedResponsibility.get("title"));
        assertNull(pseudonymizedResponsibility.get("description"));

        Map<String, Object> pseudonymizedTask = jdbcTemplate.queryForMap(
                "SELECT status, cancelled_at, title, description, blocked_reason FROM research_project_tasks WHERE id = ?",
                researchProjectTaskId
        );
        assertEquals("CANCELLED", pseudonymizedTask.get("status"));
        assertNotNull(pseudonymizedTask.get("cancelled_at"));
        assertEquals("Task content redacted after account pseudonymization.", pseudonymizedTask.get("title"));
        assertNull(pseudonymizedTask.get("description"));
        assertEquals("Blocked reason redacted after account pseudonymization.", pseudonymizedTask.get("blocked_reason"));

        // Account must become a terminal pseudonymous record.
        String accountStatus = jdbcTemplate.queryForObject(
                "SELECT account_status FROM users WHERE id = ?",
                String.class,
                targetId
        );

        assertEquals("DELETED", accountStatus);
    }


    @Test
    void pseudonymizesIdentityAndRetainsVerificationHistory() {

        lifecycleService.pseudonymizeAccount(
                adminId,
                targetId,
                "DELETE",
                DELETION_REASON
        );

        Map<String, Object> user = jdbcTemplate.queryForMap(
                """
                SELECT username, email, password_hash, account_status,
                       credential_version, deleted_at, last_login_at,
                       email_verified_at
                FROM users
                WHERE id = ?
                """,
                targetId
        );

        String pseudonymUsername = (String) user.get("username");
        String pseudonymEmail = (String) user.get("email");

        assertTrue(pseudonymUsername.matches("deleted_[0-9a-f]{24}"));
        assertTrue(pseudonymEmail.matches(
                "deleted\\+[0-9a-f-]{36}@deleted\\.invalid"
        ));
        assertFalse(targetUsername.equals(pseudonymUsername));
        assertFalse(targetEmail.equals(pseudonymEmail));
        assertFalse(PASSWORD_HASH.equals(user.get("password_hash")));
        assertEquals("DELETED", user.get("account_status"));
        assertEquals(4L, ((Number) user.get("credential_version")).longValue());
        assertNotNull(user.get("deleted_at"));
        assertNull(user.get("last_login_at"));
        assertNotNull(user.get("email_verified_at"));

        // Profile is retained as a neutral private tombstone; personal
        // biography, schedule and user-selected profile categories are gone.
        Map<String, Object> profile = jdbcTemplate.queryForMap(
                "SELECT display_name, biography, profile_visibility, availability_timezone FROM researcher_profiles WHERE user_id = ?",
                targetId
        );
        assertEquals("Deleted Researcher", profile.get("display_name"));
        assertNull(profile.get("biography"));
        assertEquals("PRIVATE", profile.get("profile_visibility"));
        assertEquals("UTC", profile.get("availability_timezone"));
        assertEquals(0L, count("researcher_profile_focus_areas", "user_id", targetId));
        assertEquals(0L, count("researcher_profile_availabilities", "user_id", targetId));

        // Institutional verification outcome and reviewer history remain,
        // while granular department/program identifiers are removed.
        Map<String, Object> affiliation = jdbcTemplate.queryForMap(
                """
                SELECT institution_code, institution_name, department_name,
                       program_name, affiliation_type, verification_status,
                       is_current, verified_by, verification_document_attempts
                FROM affiliations
                WHERE id = ?
                """,
                affiliationId
        );
        assertEquals("DIU", affiliation.get("institution_code"));
        assertEquals("Daffodil International University", affiliation.get("institution_name"));
        assertNull(affiliation.get("department_name"));
        assertNull(affiliation.get("program_name"));
        assertEquals("STUDENT", affiliation.get("affiliation_type"));
        assertEquals("VERIFIED", affiliation.get("verification_status"));
        assertEquals(false, affiliation.get("is_current"));
        assertEquals(adminId, affiliation.get("verified_by"));
        assertEquals(2, ((Number) affiliation.get("verification_document_attempts")).intValue());

        Map<String, Object> verification = jdbcTemplate.queryForMap(
                "SELECT status, verification_method, decision_reason, reviewer_id FROM verification_records WHERE id = ?",
                verificationRecordId
        );
        assertEquals("VERIFIED", verification.get("status"));
        assertEquals("ID_CARD_MANUAL", verification.get("verification_method"));
        assertTrue(((String) verification.get("decision_reason")).contains("redacted"));
        assertEquals(adminId, verification.get("reviewer_id"));

        Map<String, Object> pendingVerification = jdbcTemplate.queryForMap(
                "SELECT status, decision_reason FROM verification_records WHERE id = ?",
                pendingVerificationRecordId
        );
        assertEquals("EXPIRED", pendingVerification.get("status"));
        assertNull(pendingVerification.get("decision_reason"));

        // Private image bytes are removed idempotently; metadata remains for
        // the existing verification-retention/audit policy.
        Map<String, Object> document = jdbcTemplate.queryForMap(
                "SELECT storage_key, sha256_hex, deleted_at FROM verification_documents WHERE id = ?",
                documentId
        );
        assertEquals(storageKey, document.get("storage_key"));
        assertEquals("0".repeat(64), document.get("sha256_hex"));
        assertNotNull(document.get("deleted_at"));
        verify(storageService).delete(storageKey, "image/png");

        // A document whose bytes had already been removed by the regular
        // retention worker must also lose its checksum during account deletion.
        Map<String, Object> previouslyDeletedDocument = jdbcTemplate.queryForMap(
                "SELECT storage_key, sha256_hex, deleted_at FROM verification_documents WHERE id = ?",
                previouslyDeletedDocumentId
        );
        assertEquals(previouslyDeletedStorageKey, previouslyDeletedDocument.get("storage_key"));
        assertEquals("0".repeat(64), previouslyDeletedDocument.get("sha256_hex"));
        assertNotNull(previouslyDeletedDocument.get("deleted_at"));
        org.mockito.Mockito.verify(storageService, org.mockito.Mockito.never())
                .delete(previouslyDeletedStorageKey, "image/jpeg");

        // OTP challenge history is retained under the reserved pseudonym,
        // active challenges are superseded, and unconsumed tokens are revoked.
        Map<String, Object> signupChallenge = jdbcTemplate.queryForMap(
                "SELECT email, purpose, status, closed_at, otp_verifier FROM email_otp_challenges WHERE id = ?",
                signupChallengeId
        );
        assertEquals(pseudonymEmail, signupChallenge.get("email"));
        assertEquals("SIGNUP", signupChallenge.get("purpose"));
        assertEquals("SUPERSEDED", signupChallenge.get("status"));
        assertNotNull(signupChallenge.get("closed_at"));
        assertEquals(32, ((byte[]) signupChallenge.get("otp_verifier")).length);
        assertTrue(java.util.Arrays.equals(
                new byte[32],
                (byte[]) signupChallenge.get("otp_verifier")
        ));

        Map<String, Object> resetChallenge = jdbcTemplate.queryForMap(
                "SELECT email, purpose, status, closed_at FROM email_otp_challenges WHERE id = ?",
                passwordResetChallengeId
        );
        assertEquals(pseudonymEmail, resetChallenge.get("email"));
        assertEquals("PASSWORD_RESET", resetChallenge.get("purpose"));
        assertEquals("SUPERSEDED", resetChallenge.get("status"));
        assertNotNull(resetChallenge.get("closed_at"));

        assertNotNull(jdbcTemplate.queryForObject(
                "SELECT revoked_at FROM signup_tokens WHERE challenge_id = ?",
                Object.class,
                signupChallengeId
        ));
        assertNotNull(jdbcTemplate.queryForObject(
                "SELECT revoked_at FROM password_reset_tokens WHERE challenge_id = ?",
                Object.class,
                passwordResetChallengeId
        ));

        // HMAC rate-limit buckets tied to the former email, its OTP challenges,
        // and account ID are removed. Shared IP-based buckets are not touched.
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.OTP_REQUEST_EMAIL, targetEmail));
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.OTP_VERIFY_EMAIL, targetEmail));
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.OTP_VERIFY_CHALLENGE, signupChallengeId.toString()));
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.OTP_VERIFY_CHALLENGE, passwordResetChallengeId.toString()));
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY, targetId.toString()));
        assertEquals(0L, countRateLimitBuckets(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY, targetId.toString()));

        // No pending notification can be dispatched to the former email.
        Map<String, Object> notification = jdbcTemplate.queryForMap(
                """
                SELECT recipient_email, recipient_username, delivery_status,
                       decision_reason, last_error
                FROM affiliation_verification_email_outbox
                WHERE verification_record_id = ?
                """,
                verificationRecordId
        );
        assertEquals(pseudonymEmail, notification.get("recipient_email"));
        assertEquals(pseudonymUsername, notification.get("recipient_username"));
        assertEquals("DEAD", notification.get("delivery_status"));
        assertTrue(((String) notification.get("decision_reason")).contains("redacted"));
        assertTrue(((String) notification.get("last_error")).contains("pseudonymized"));

        // Existing lifecycle events are preserved; one terminal event is added.
        assertEquals(2L, count("account_lifecycle_audit_events", "target_user_id", targetId));
        assertEquals(1L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account_lifecycle_audit_events WHERE target_user_id = ? AND action_type = 'ACCOUNT_PSEUDONYMIZED'",
                Long.class,
                targetId
        ));

        // Verification document review audit remains available. Any historical
        // event whose actor snapshot belonged to the removed researcher is
        // pseudonymized; Admin reviewer identity remains attributable while
        // free-text decision reasons are redacted.
        assertEquals(3L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM affiliation_verification_audit_events WHERE document_id = ?",
                Long.class,
                documentId
        ));
        assertEquals(1L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM affiliation_verification_audit_events WHERE document_id = ? AND actor_user_id = ? AND actor_username = ?",
                Long.class,
                documentId,
                targetId,
                pseudonymUsername
        ));
        assertEquals(2L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM affiliation_verification_audit_events WHERE document_id = ? AND actor_user_id = ? AND actor_username = ?",
                Long.class,
                documentId,
                adminId,
                adminUsername
        ));
        assertEquals(1L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM affiliation_verification_audit_events WHERE document_id = ? AND event_type = 'DECISION_REJECTED' AND reason = 'Verification decision details redacted after account pseudonymization.'",
                Long.class,
                documentId
        ));
        assertEquals(1L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account_lifecycle_audit_events WHERE target_user_id = ? AND action_type = 'ACCOUNT_DEACTIVATED' AND reason = 'Administrative reason redacted after account pseudonymization.'",
                Long.class,
                targetId
        ));

        Map<String, Object> application = jdbcTemplate.queryForMap(
                "SELECT application_statement, status, decision_note FROM opportunity_applications WHERE id = ?",
                applicationId
        );
        assertEquals(
                "Application content redacted after account pseudonymization.",
                application.get("application_statement")
        );
        assertEquals("REJECTED", application.get("status"));
        assertEquals(
                "Decision note redacted after account pseudonymization.",
                application.get("decision_note")
        );

        // Role and verification rows are deliberately retained.
        assertEquals(1L, count("user_roles", "user_id", targetId));
        assertEquals(2L, count("verification_records", "user_id", targetId));
    }

    @Test
    void pseudonymizesActiveStudentAndSuspendedFacultyAndRejectsRepeatDeletion() {

        UUID activeStudentId = createUser(
                "active" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                "active-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                        + "@integration.researchgate.test",
                "STUDENT",
                "ACTIVE",
                0L
        );

        UUID suspendedFacultyId = createUser(
                "faculty" + UUID.randomUUID().toString().replace("-", "").substring(0, 8),
                "faculty-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8)
                        + "@integration.researchgate.test",
                "FACULTY",
                "SUSPENDED",
                2L
        );

        lifecycleService.pseudonymizeAccount(
                adminId,
                activeStudentId,
                "DELETE",
                DELETION_REASON
        );

        lifecycleService.pseudonymizeAccount(
                adminId,
                suspendedFacultyId,
                "DELETE",
                DELETION_REASON
        );

        Map<String, Object> activeStudent = jdbcTemplate.queryForMap(
                "SELECT account_status, credential_version, deleted_at, email FROM users WHERE id = ?",
                activeStudentId
        );
        assertEquals("DELETED", activeStudent.get("account_status"));
        assertEquals(1L, ((Number) activeStudent.get("credential_version")).longValue());
        assertNotNull(activeStudent.get("deleted_at"));
        assertTrue(((String) activeStudent.get("email")).endsWith("@deleted.invalid"));

        Map<String, Object> suspendedFaculty = jdbcTemplate.queryForMap(
                "SELECT account_status, credential_version, deleted_at, email FROM users WHERE id = ?",
                suspendedFacultyId
        );
        assertEquals("DELETED", suspendedFaculty.get("account_status"));
        assertEquals(3L, ((Number) suspendedFaculty.get("credential_version")).longValue());
        assertNotNull(suspendedFaculty.get("deleted_at"));
        assertTrue(((String) suspendedFaculty.get("email")).endsWith("@deleted.invalid"));

        assertEquals(1L, count("account_lifecycle_audit_events", "target_user_id", activeStudentId));
        assertEquals(1L, count("account_lifecycle_audit_events", "target_user_id", suspendedFacultyId));

        // A pseudonymized account is terminal and cannot be deleted a second time.
        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.pseudonymizeAccount(
                        adminId,
                        activeStudentId,
                        "DELETE",
                        DELETION_REASON
                )
        );

        assertEquals(1L, count("account_lifecycle_audit_events", "target_user_id", activeStudentId));
    }

    @Test
    void rejectsMixedRoleAdminWithoutChangingAnyIdentityData() {

        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, role_code, granted_at) VALUES (?, 'ADMIN', CURRENT_TIMESTAMP)",
                targetId
        );

        long auditEventsBefore = count(
                "account_lifecycle_audit_events",
                "target_user_id",
                targetId
        );

        assertThrows(
                ResponseStatusException.class,
                () -> lifecycleService.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        DELETION_REASON
                )
        );

        Map<String, Object> user = jdbcTemplate.queryForMap(
                "SELECT username, email, account_status FROM users WHERE id = ?",
                targetId
        );
        assertEquals(targetUsername, user.get("username"));
        assertEquals(targetEmail, user.get("email"));
        assertEquals("DEACTIVATED", user.get("account_status"));

        // setUp() deliberately creates one historical deactivation event.
        // A rejected mixed-role deletion must preserve that event and must
        // not append a new ACCOUNT_PSEUDONYMIZED event.
        assertEquals(
                auditEventsBefore,
                count("account_lifecycle_audit_events", "target_user_id", targetId)
        );
        assertEquals(0L, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account_lifecycle_audit_events "
                        + "WHERE target_user_id = ? AND action_type = 'ACCOUNT_PSEUDONYMIZED'",
                Long.class,
                targetId
        ));
    }

    @Test
    void rollsBackDatabasePseudonymizationWhenAuditPersistenceFails() {

        doThrow(new IllegalStateException("Simulated lifecycle audit failure"))
                .when(auditRepository)
                .save(any(AccountLifecycleAuditEvent.class));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> lifecycleService.pseudonymizeAccount(
                        adminId,
                        targetId,
                        "DELETE",
                        DELETION_REASON
                )
        );

        assertEquals("Simulated lifecycle audit failure", exception.getMessage());

        Map<String, Object> user = jdbcTemplate.queryForMap(
                "SELECT username, email, account_status, credential_version, deleted_at FROM users WHERE id = ?",
                targetId
        );
        assertEquals(targetUsername, user.get("username"));
        assertEquals(targetEmail, user.get("email"));
        assertEquals("DEACTIVATED", user.get("account_status"));
        assertEquals(3L, ((Number) user.get("credential_version")).longValue());
        assertNull(user.get("deleted_at"));

        Map<String, Object> profile = jdbcTemplate.queryForMap(
                "SELECT display_name, biography FROM researcher_profiles WHERE user_id = ?",
                targetId
        );
        assertEquals("Mst. Example Student", profile.get("display_name"));
        assertEquals("Personal biography for rollback test", profile.get("biography"));

        Map<String, Object> challenge = jdbcTemplate.queryForMap(
                "SELECT email, status FROM email_otp_challenges WHERE id = ?",
                signupChallengeId
        );
        assertEquals(targetEmail, challenge.get("email"));
        assertEquals("PENDING", challenge.get("status"));

        Map<String, Object> resetChallenge = jdbcTemplate.queryForMap(
                "SELECT email, status FROM email_otp_challenges WHERE id = ?",
                passwordResetChallengeId
        );
        assertEquals(targetEmail, resetChallenge.get("email"));
        assertEquals("VERIFIED", resetChallenge.get("status"));

        assertEquals(
                1L,
                countRateLimitBuckets(RateLimitBucketType.OTP_REQUEST_EMAIL, targetEmail),
                "The rate-limit cleanup must roll back with the pseudonymization transaction."
        );

        Map<String, Object> notification = jdbcTemplate.queryForMap(
                "SELECT recipient_email, delivery_status FROM affiliation_verification_email_outbox WHERE verification_record_id = ?",
                verificationRecordId
        );
        assertEquals(targetEmail, notification.get("recipient_email"));
        assertEquals("PENDING", notification.get("delivery_status"));

        assertNull(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM verification_documents WHERE id = ?",
                Object.class,
                documentId
        ));

        assertEquals(1L, count("account_lifecycle_audit_events", "target_user_id", targetId));

        Map<String, Object> application = jdbcTemplate.queryForMap(
                "SELECT application_statement, status, decision_note FROM opportunity_applications WHERE id = ?",
                applicationId
        );
        assertEquals(
                "This private statement includes the former researcher identity.",
                application.get("application_statement")
        );
        assertEquals("REJECTED", application.get("status"));
        assertEquals(
                "Review note references Mst. Example Student for pseudonymization.",
                application.get("decision_note")
        );
    }

    private UUID createUser(
            String username,
            String email,
            String roleCode,
            String status,
            long credentialVersion
    ) {

        UUID userId = UUID.randomUUID();

        jdbcTemplate.update(
                """
                INSERT INTO users (
                    id, username, email, password_hash, account_status,
                    email_verified_at, credential_version, version,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, 0,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                userId,
                username,
                email,
                PASSWORD_HASH,
                status,
                credentialVersion
        );

        jdbcTemplate.update(
                """
                INSERT INTO user_roles (user_id, role_code, granted_at, granted_by)
                VALUES (?, ?, CURRENT_TIMESTAMP, ?)
                """,
                userId,
                roleCode,
                null
        );

        createdUserIds.add(userId);
        return userId;
    }

    private void createAcademicAndVerificationHistory() {

        Instant now = Instant.now();
        Instant reviewedAt = now.minusSeconds(3600);
        Instant submittedAt = now.minusSeconds(7200);

        jdbcTemplate.update(
                """
                INSERT INTO researcher_profiles (
                    user_id, display_name, biography, profile_visibility,
                    availability_timezone, version, created_at, updated_at
                )
                VALUES (?, 'Mst. Example Student', 'Personal biography for rollback test',
                        'PUBLIC', 'Asia/Dhaka', 0, ?, ?)
                """,
                targetId,
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO researcher_profile_focus_areas (
                    id, user_id, category, name, display_order, created_at, updated_at
                )
                VALUES (?, ?, 'INTEREST', 'Artificial Intelligence', 0, ?, ?)
                """,
                UUID.randomUUID(),
                targetId,
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO researcher_profile_availabilities (
                    id, user_id, day_of_week, start_time, end_time, created_at, updated_at
                )
                VALUES (?, ?, 'MONDAY', '09:00', '11:00', ?, ?)
                """,
                UUID.randomUUID(),
                targetId,
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO affiliations (
                    id, user_id, institution_code, institution_name,
                    department_name, program_name, affiliation_type,
                    verification_status, is_current, verified_at, verified_by,
                    submitted_at, version, created_at, updated_at,
                    verification_document_attempts
                )
                VALUES (?, ?, 'DIU', 'Daffodil International University',
                        'Computer Science and Engineering', 'B.Sc in CSE',
                        'STUDENT', 'VERIFIED', TRUE, ?, ?, ?, 0, ?, ?, 2)
                """,
                affiliationId,
                targetId,
                Timestamp.from(reviewedAt),
                adminId,
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO verification_records (
                    id, user_id, affiliation_id, claim_type,
                    verification_method, status, reviewer_id,
                    decision_reason, reviewed_at, created_at
                )
                VALUES (?, ?, ?, 'STUDENT_AFFILIATION', 'ID_CARD_MANUAL',
                        'VERIFIED', ?, 'Original verification decision details', ?, ?)
                """,
                verificationRecordId,
                targetId,
                affiliationId,
                adminId,
                Timestamp.from(reviewedAt),
                Timestamp.from(submittedAt)
        );

        createOpportunityApplicationHistory();

        pendingVerificationRecordId = pendingVerificationRecordId == null
                ? UUID.randomUUID()
                : pendingVerificationRecordId;

        jdbcTemplate.update(
                """
                INSERT INTO verification_records (
                    id, user_id, affiliation_id, claim_type,
                    verification_method, status, reviewer_id,
                    decision_reason, reviewed_at, created_at
                )
                VALUES (?, ?, ?, 'STUDENT_AFFILIATION', 'ID_CARD_SUBMITTED',
                        'PENDING', NULL, NULL, NULL, ?)
                """,
                pendingVerificationRecordId,
                targetId,
                affiliationId,
                Timestamp.from(submittedAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO verification_documents (
                    id, verification_record_id, storage_key, content_type,
                    file_size_bytes, sha256_hex, uploaded_by_user_id, uploaded_at
                )
                VALUES (?, ?, ?, 'image/png', 128, ?, ?, ?)
                """,
                documentId,
                verificationRecordId,
                storageKey,
                "a".repeat(64),
                targetId,
                Timestamp.from(submittedAt)
        );

        previouslyDeletedDocumentId = UUID.randomUUID();
        previouslyDeletedStorageKey = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO verification_documents (
                    id, verification_record_id, storage_key, content_type,
                    file_size_bytes, sha256_hex, uploaded_by_user_id,
                    uploaded_at, deleted_at
                )
                VALUES (?, ?, ?, 'image/jpeg', 96, ?, ?, ?, ?)
                """,
                previouslyDeletedDocumentId,
                pendingVerificationRecordId,
                previouslyDeletedStorageKey,
                "b".repeat(64),
                targetId,
                Timestamp.from(submittedAt),
                Timestamp.from(submittedAt.plusSeconds(120))
        );

        jdbcTemplate.update(
                """
                INSERT INTO affiliation_verification_audit_events (
                    id, verification_record_id, document_id, actor_user_id,
                    actor_username, event_type, reason, occurred_at
                )
                VALUES (?, ?, ?, ?, ?, 'DOCUMENT_VIEWED', NULL, ?)
                """,
                UUID.randomUUID(),
                verificationRecordId,
                documentId,
                adminId,
                adminUsername,
                Timestamp.from(reviewedAt)
        );

        // Historical actor snapshots may reference the account being removed.
        // This event ensures the pseudonymization path scrubs that snapshot too.
        jdbcTemplate.update(
                """
                INSERT INTO affiliation_verification_audit_events (
                    id, verification_record_id, document_id, actor_user_id,
                    actor_username, event_type, reason, occurred_at
                )
                VALUES (?, ?, ?, ?, ?, 'DOCUMENT_VIEWED', NULL, ?)
                """,
                UUID.randomUUID(),
                verificationRecordId,
                documentId,
                targetId,
                targetUsername,
                Timestamp.from(reviewedAt.plusSeconds(1))
        );

        jdbcTemplate.update(
                """
                INSERT INTO affiliation_verification_audit_events (
                    id, verification_record_id, document_id, actor_user_id,
                    actor_username, event_type, reason, occurred_at
                )
                VALUES (?, ?, ?, ?, ?, 'DECISION_REJECTED', ?, ?)
                """,
                UUID.randomUUID(),
                verificationRecordId,
                documentId,
                adminId,
                adminUsername,
                "Reviewer note mentions Mst. Example Student and needs redaction",
                Timestamp.from(reviewedAt.plusSeconds(2))
        );
    }

    private void createOpportunityApplicationHistory() {

        Instant createdAt = Instant.now().minusSeconds(1800);
        adminAffiliationId = UUID.randomUUID();
        applicationOpportunityId = UUID.randomUUID();
        applicationRoleId = UUID.randomUUID();
        applicationId = UUID.randomUUID();

        // This affiliation is a minimal retained owner reference for the
        // database-level pseudonymization fixture; this test does not call
        // opportunity APIs or assert eligibility for this Admin-owned row.
        jdbcTemplate.update(
                """
                INSERT INTO affiliations (
                    id, user_id, institution_code, institution_name,
                    affiliation_type, verification_status, is_current,
                    submitted_at, version, created_at, updated_at
                )
                VALUES (?, ?, 'DIU', 'Daffodil International University',
                        'FACULTY', 'PENDING', TRUE, ?, 0, ?, ?)
                """,
                adminAffiliationId,
                adminId,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO research_opportunities (
                    id, creator_user_id, creator_affiliation_id, title,
                    summary, research_area, project_stage,
                    application_deadline_at, status, published_at,
                    version, created_at, updated_at
                )
                VALUES (?, ?, ?, 'Pseudonymization Test Opportunity',
                        'This application fixture tests content retention policy.',
                        'Computer Science', 'PLANNING', ?, 'OPEN', ?, 0, ?, ?)
                """,
                applicationOpportunityId,
                adminId,
                adminAffiliationId,
                Timestamp.from(createdAt.plusSeconds(86_400)),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO opportunity_roles (
                    id, opportunity_id, role_name, openings_total,
                    filled_openings, display_order, version, created_at, updated_at
                )
                VALUES (?, ?, 'Application Review Test Role', 1, 0, 0, 0, ?, ?)
                """,
                applicationRoleId,
                applicationOpportunityId,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO opportunity_applications (
                    id, opportunity_id, opportunity_role_id,
                    applicant_user_id, applicant_affiliation_id,
                    application_statement, status, submitted_at,
                    reviewed_at, reviewed_by_user_id, decision_note,
                    version, created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?,
                        'This private statement includes the former researcher identity.',
                        'REJECTED', ?, ?, ?,
                        'Review note references Mst. Example Student for pseudonymization.',
                        0, ?, ?)
                """,
                applicationId,
                applicationOpportunityId,
                applicationRoleId,
                targetId,
                affiliationId,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt.plusSeconds(300)),
                adminId,
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );
    }


    private void createEmailAuthenticationArtifacts() {

        Instant now = Instant.now();
        Instant createdAt = now.minusSeconds(60);

        // Signup and password-reset challenges are separate purposes in the
        // production schema and must be represented as separate rows.
        jdbcTemplate.update(
                """
                INSERT INTO email_otp_challenges (
                    id, email, account_type, purpose, otp_verifier, status,
                    failed_attempts, expires_at, resend_available_at,
                    created_at, updated_at
                )
                VALUES (?, ?, 'STUDENT', 'SIGNUP', decode(repeat('ab', 32), 'hex'),
                        'PENDING', 0, ?, ?, ?, ?)
                """,
                signupChallengeId,
                targetEmail,
                Timestamp.from(now.plusSeconds(300)),
                Timestamp.from(createdAt.plusSeconds(60)),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO email_otp_challenges (
                    id, email, account_type, purpose, otp_verifier, status,
                    failed_attempts, expires_at, resend_available_at,
                    verified_at, created_at, updated_at
                )
                VALUES (?, ?, 'STUDENT', 'PASSWORD_RESET', decode(repeat('ef', 32), 'hex'),
                        'VERIFIED', 0, ?, ?, ?, ?, ?)
                """,
                passwordResetChallengeId,
                targetEmail,
                Timestamp.from(now.plusSeconds(300)),
                Timestamp.from(createdAt.plusSeconds(60)),
                Timestamp.from(now.minusSeconds(30)),
                Timestamp.from(createdAt),
                Timestamp.from(createdAt)
        );

        jdbcTemplate.update(
                """
                INSERT INTO signup_tokens (
                    id, challenge_id, token_digest, issued_at, expires_at
                )
                VALUES (?, ?, decode(repeat('cd', 32), 'hex'), ?, ?)
                """,
                UUID.randomUUID(),
                signupChallengeId,
                Timestamp.from(now.minusSeconds(30)),
                Timestamp.from(now.plusSeconds(600))
        );

        jdbcTemplate.update(
                """
                INSERT INTO password_reset_tokens (
                    id, challenge_id, token_digest, issued_at, expires_at
                )
                VALUES (?, ?, decode(repeat('ef', 32), 'hex'), ?, ?)
                """,
                UUID.randomUUID(),
                passwordResetChallengeId,
                Timestamp.from(now.minusSeconds(30)),
                Timestamp.from(now.plusSeconds(600))
        );
    }

    private void createRateLimitArtifacts() {
        insertRateLimitBucket(RateLimitBucketType.OTP_REQUEST_EMAIL, targetEmail);
        insertRateLimitBucket(RateLimitBucketType.OTP_VERIFY_EMAIL, targetEmail);
        insertRateLimitBucket(RateLimitBucketType.OTP_VERIFY_CHALLENGE, signupChallengeId.toString());
        insertRateLimitBucket(RateLimitBucketType.OTP_VERIFY_CHALLENGE, passwordResetChallengeId.toString());
        insertRateLimitBucket(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY, targetId.toString());
        insertRateLimitBucket(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY, targetId.toString());
    }

    private void insertRateLimitBucket(RateLimitBucketType type, String subject) {
        byte[] digest = rateLimitDigestService.createDigest(type, subject);
        Instant now = Instant.now();
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO rate_limit_buckets (
                        id, bucket_type, subject_digest, window_started_at,
                        window_ends_at, request_count, created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, ?, 1, ?, ?)
                    """,
                    UUID.randomUUID(),
                    type.name(),
                    digest,
                    Timestamp.from(now.minusSeconds(30)),
                    Timestamp.from(now.plusSeconds(330)),
                    Timestamp.from(now),
                    Timestamp.from(now)
            );
        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    private long countRateLimitBuckets(RateLimitBucketType type, String subject) {
        byte[] digest = rateLimitDigestService.createDigest(type, subject);
        try {
            Long count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM rate_limit_buckets WHERE bucket_type = ? AND subject_digest = ?",
                    Long.class,
                    type.name(),
                    digest
            );
            return count == null ? 0L : count;
        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    private void cleanupRateLimitArtifacts() {
        cleanupRateLimitBucket(RateLimitBucketType.OTP_REQUEST_EMAIL, targetEmail);
        cleanupRateLimitBucket(RateLimitBucketType.OTP_VERIFY_EMAIL, targetEmail);
        if (signupChallengeId != null) {
            cleanupRateLimitBucket(RateLimitBucketType.OTP_VERIFY_CHALLENGE, signupChallengeId.toString());
        }
        if (passwordResetChallengeId != null) {
            cleanupRateLimitBucket(RateLimitBucketType.OTP_VERIFY_CHALLENGE, passwordResetChallengeId.toString());
        }
        if (targetId != null) {
            cleanupRateLimitBucket(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY, targetId.toString());
            cleanupRateLimitBucket(RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY, targetId.toString());
        }
    }

    private void cleanupRateLimitBucket(RateLimitBucketType type, String subject) {
        byte[] digest = rateLimitDigestService.createDigest(type, subject);
        try {
            jdbcTemplate.update(
                    "DELETE FROM rate_limit_buckets WHERE bucket_type = ? AND subject_digest = ?",
                    type.name(),
                    digest
            );
        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    private void createPendingNotification() {

        Instant now = Instant.now();

        jdbcTemplate.update(
                """
                INSERT INTO affiliation_verification_email_outbox (
                    id, verification_record_id, recipient_email,
                    recipient_username, institution_name, affiliation_type,
                    verification_status, decision_reason, reviewed_at,
                    delivery_status, attempt_count, next_attempt_at,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, 'Daffodil International University',
                        'STUDENT', 'VERIFIED', 'Original notification decision reason', ?,
                        'PENDING', 0, ?, ?, ?)
                """,
                UUID.randomUUID(),
                verificationRecordId,
                targetEmail,
                targetUsername,
                Timestamp.from(now.minusSeconds(3600)),
                Timestamp.from(now),
                Timestamp.from(now),
                Timestamp.from(now)
        );
    }

    private void createPreviousLifecycleAuditEvent() {

        jdbcTemplate.update(
                """
                INSERT INTO account_lifecycle_audit_events (
                    id, actor_user_id, target_user_id, actor_username_snapshot,
                    action_type, previous_status, new_status, reason, occurred_at
                )
                VALUES (?, ?, ?, ?, 'ACCOUNT_DEACTIVATED', 'ACTIVE',
                        'DEACTIVATED', 'Initial administrative deactivation', CURRENT_TIMESTAMP)
                """,
                UUID.randomUUID(),
                adminId,
                targetId,
                adminUsername
        );
    }

    private long count(String table, String column, UUID value) {
        // Table/column names are internal constants at call sites; the value
        // itself remains a bound SQL parameter.
        Long result = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + column + " = ?",
                Long.class,
                value
        );
        return result == null ? 0L : result;
    }
}
