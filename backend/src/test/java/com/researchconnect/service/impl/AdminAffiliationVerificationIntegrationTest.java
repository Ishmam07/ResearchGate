package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAffiliationVerificationDecisionRequest;
import com.researchconnect.dto.AdminAffiliationVerificationDecisionResponse;
import com.researchconnect.dto.AdminAffiliationVerificationQueueResponse;
import com.researchconnect.dto.PrivateVerificationDocumentContent;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationEmailOutbox;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AdminAffiliationVerificationDecision;
import com.researchconnect.enums.AffiliationVerificationAuditEventType;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.enums.NotificationDeliveryStatus;
import com.researchconnect.service.AdminAffiliationVerificationService;
import com.researchconnect.service.AffiliationVerificationEmailNotificationService;
import com.researchconnect.service.NotificationEmailService;
import com.researchconnect.repository.AffiliationVerificationEmailOutboxRepository;
import com.researchconnect.service.AffiliationVerificationDocumentUploadService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
class AdminAffiliationVerificationIntegrationTest {

    private static final String EMAIL_OWNERSHIP_OTP =
            "EMAIL_OWNERSHIP_OTP";

    private static final String ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    private static final String ID_CARD_SUBMITTED =
            "ID_CARD_SUBMITTED";

    private static final Path TEST_STORAGE_DIRECTORY =
            Path.of(
                    System.getProperty("java.io.tmpdir"),
                    "researchconnect-admin-it-" + UUID.randomUUID()
            ).toAbsolutePath().normalize();

    @DynamicPropertySource
    static void configurePrivateStorage(
            DynamicPropertyRegistry registry
    ) {
        registry.add(
                "researchconnect.storage.private-document-directory",
                () -> TEST_STORAGE_DIRECTORY.toString()
        );
    }

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminAffiliationVerificationService adminService;

    @Autowired
    private AffiliationVerificationDocumentUploadService uploadService;

    @Autowired
    private AffiliationVerificationEmailNotificationService notificationService;

    @Autowired
    private AffiliationVerificationEmailOutboxRepository notificationOutboxRepository;

    @MockitoBean
    private NotificationEmailService notificationEmailService;

    private TransactionTemplate transactionTemplate;

    private String testEmailPrefix;

    // ==========================================
    // SETUP AND TEST DATABASE GUARD
    // ==========================================

    @BeforeEach
    void setUp() {
        transactionTemplate =
                new TransactionTemplate(transactionManager);

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Admin integration tests must never use the development database."
        );

        testEmailPrefix = "admin-it-" + UUID.randomUUID();

        createTestStorageDirectory();
        clearStorageFiles();
    }

    // ==========================================
    // CLEAN UP TEST DATA
    // ==========================================

    @AfterEach
    void cleanUp() {
        if (testEmailPrefix != null) {
            String emailPattern =
                    testEmailPrefix
                            + "-%@integration.researchconnect.test";

            jdbcTemplate.update(
                    """
                    DELETE FROM affiliation_verification_email_outbox
                    WHERE verification_record_id IN (
                        SELECT vr.id
                        FROM verification_records vr
                        JOIN users u ON u.id = vr.user_id
                        WHERE u.email LIKE ?
                    )
                    """,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM affiliation_verification_audit_events
                    WHERE actor_user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                    OR verification_record_id IN (
                        SELECT vr.id
                        FROM verification_records vr
                        JOIN users u ON u.id = vr.user_id
                        WHERE u.email LIKE ?
                    )
                    OR document_id IN (
                        SELECT d.id
                        FROM verification_documents d
                        JOIN users u ON u.id = d.uploaded_by_user_id
                        WHERE u.email LIKE ?
                    )
                    """,
                    emailPattern,
                    emailPattern,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM verification_documents
                    WHERE uploaded_by_user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                    OR verification_record_id IN (
                        SELECT vr.id
                        FROM verification_records vr
                        JOIN users u ON u.id = vr.user_id
                        WHERE u.email LIKE ?
                    )
                    """,
                    emailPattern,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM verification_records
                    WHERE user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                    """,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM affiliations
                    WHERE user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                    """,
                    emailPattern
            );

            // user_roles are deleted by the users FK cascade.

            jdbcTemplate.update(
                    "DELETE FROM users WHERE email LIKE ?",
                    emailPattern
            );
        }

        clearStorageFiles();
    }

    @AfterAll
    static void removeTemporaryStorage() {
        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return;
        }

        try (Stream<Path> paths =
                     Files.walk(TEST_STORAGE_DIRECTORY)) {

            for (Path path : paths
                    .sorted(Comparator.reverseOrder())
                    .toList()) {
                Files.deleteIfExists(path);
            }

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to remove Admin integration test storage.",
                    exception
            );
        }
    }

    // ==========================================
    // TEST 1: QUEUE INCLUDES ONLY UPLOADED CARDS
    // ==========================================

    @Test
    void queueContainsSubmittedIdCardsButNotOtpOnlyRequests() {
        UUID adminId = createAdmin();

        Fixture otpOnlyFixture =
                createPendingDiuStudentAffiliation();

        Fixture submittedFixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(submittedFixture);

        AdminAffiliationVerificationQueueResponse response =
                adminService.getPendingQueue(adminId, 0, 20);

        assertTrue(
                response.items().stream()
                        .anyMatch(item ->
                                item.verificationRecordId().equals(
                                        submittedFixture.verificationRecordId()
                                )
                        ),
                "Uploaded ID-card request should appear in the queue."
        );

        assertFalse(
                response.items().stream()
                        .anyMatch(item ->
                                item.verificationRecordId().equals(
                                        otpOnlyFixture.verificationRecordId()
                                )
                        ),
                "An OTP-only request must not appear in the Admin review queue."
        );
    }

    // ==========================================
    // TEST 2: ADMIN CAN READ PRIVATE DOCUMENT
    // ==========================================

    @Test
    void activeAdminCanReadPendingPrivateDocument() throws IOException {
        UUID adminId = createAdmin();

        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        PrivateVerificationDocumentContent content =
                adminService.getPendingDocument(
                        adminId,
                        fixture.verificationRecordId()
                );

        assertEquals("image/png", content.contentType());

        assertTrue(content.bytes().length > 0);

        BufferedImage decoded = ImageIO.read(
                new ByteArrayInputStream(content.bytes())
        );

        assertNotNull(
                decoded,
                "The private document endpoint must return valid image bytes."
        );

        var auditHistory = adminService.getAuditHistory(
                adminId,
                fixture.verificationRecordId(),
                0,
                20
        );

        assertEquals(1, auditHistory.totalElements());
        assertEquals(
                AffiliationVerificationAuditEventType.DOCUMENT_VIEWED,
                auditHistory.items().get(0).eventType()
        );
        assertEquals(adminId, auditHistory.items().get(0).actorUserId());
        assertNotNull(auditHistory.items().get(0).actorUsername());
        assertNull(auditHistory.items().get(0).reason());
    }

    // ==========================================
    // TEST 3: APPROVAL UPDATES BOTH RECORDS
    // ==========================================

    @Test
    void approvalMarksAffiliationVerifiedAndRecordsReviewer() {
        UUID adminId = createAdmin();

        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        // A successful private image retrieval must be audited.
        adminService.getPendingDocument(
                adminId,
                fixture.verificationRecordId()
        );

        String reason =
                "DIU ID card details matched the claimed affiliation.";

        AdminAffiliationVerificationDecisionResponse response =
                adminService.decide(
                        adminId,
                        fixture.verificationRecordId(),
                        new AdminAffiliationVerificationDecisionRequest(
                                AdminAffiliationVerificationDecision.APPROVE,
                                reason
                        )
                );

        assertEquals(
                VerificationStatus.VERIFIED,
                response.verificationStatus()
        );

        assertEquals(adminId, response.reviewerId());
        assertEquals(reason, response.decisionReason());
        assertNotNull(response.reviewedAt());

        AffiliationVerificationEmailOutbox queuedEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        assertEquals(NotificationDeliveryStatus.PENDING, queuedEmail.getDeliveryStatus());
        assertEquals("VERIFIED", queuedEmail.getVerificationStatus().name());
        assertEquals("Daffodil International University", queuedEmail.getInstitutionName());
        assertEquals(reason, queuedEmail.getDecisionReason());
        assertEquals(0, queuedEmail.getAttemptCount());
        assertEquals(
                jdbcTemplate.queryForObject(
                        "SELECT email FROM users WHERE id = ?",
                        String.class,
                        fixture.userId()
                ),
                queuedEmail.getRecipientEmail()
        );

        Map<String, Object> state = readDecisionState(
                fixture.verificationRecordId()
        );

        assertEquals("VERIFIED", state.get("verification_status"));
        assertEquals("VERIFIED", state.get("affiliation_status"));
        assertEquals(ID_CARD_REVIEW, state.get("verification_method"));
        assertEquals(adminId, state.get("reviewer_id"));
        assertEquals(adminId, state.get("verified_by"));
        assertNotNull(state.get("reviewed_at"));
        assertNotNull(state.get("verified_at"));
        assertEquals(reason, state.get("decision_reason"));
        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        fixture.affiliationId()
                ),
                "A successful Admin approval must reset the current cycle's attempt counter."
        );

        var auditHistory = adminService.getAuditHistory(
                adminId,
                fixture.verificationRecordId(),
                0,
                20
        );

        assertEquals(2, auditHistory.totalElements());
        assertEquals(
                AffiliationVerificationAuditEventType.DECISION_APPROVED,
                auditHistory.items().get(0).eventType()
        );
        assertEquals(reason, auditHistory.items().get(0).reason());
        assertEquals(adminId, auditHistory.items().get(0).actorUserId());
        assertEquals(
                AffiliationVerificationAuditEventType.DOCUMENT_VIEWED,
                auditHistory.items().get(1).eventType()
        );
    }

    // ==========================================
    // TEST 4: REJECTION UPDATES BOTH RECORDS
    // ==========================================

    @Test
    void rejectionMarksAffiliationRejectedAndRecordsReason() {
        UUID adminId = createAdmin();

        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        String reason =
                "Submitted card does not match the claimed affiliation.";

        AdminAffiliationVerificationDecisionResponse response =
                adminService.decide(
                        adminId,
                        fixture.verificationRecordId(),
                        new AdminAffiliationVerificationDecisionRequest(
                                AdminAffiliationVerificationDecision.REJECT,
                                reason
                        )
                );

        assertEquals(
                VerificationStatus.REJECTED,
                response.verificationStatus()
        );

        assertEquals(adminId, response.reviewerId());
        assertEquals(reason, response.decisionReason());
        assertNotNull(response.reviewedAt());

        AffiliationVerificationEmailOutbox queuedEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        assertEquals(NotificationDeliveryStatus.PENDING, queuedEmail.getDeliveryStatus());
        assertEquals(VerificationStatus.REJECTED, queuedEmail.getVerificationStatus());
        assertEquals(reason, queuedEmail.getDecisionReason());

        Map<String, Object> state = readDecisionState(
                fixture.verificationRecordId()
        );

        assertEquals("REJECTED", state.get("verification_status"));
        assertEquals("REJECTED", state.get("affiliation_status"));
        assertEquals(ID_CARD_REVIEW, state.get("verification_method"));
        assertEquals(adminId, state.get("reviewer_id"));
        assertNull(state.get("verified_by"));
        assertNull(state.get("verified_at"));
        assertNotNull(state.get("reviewed_at"));
        assertEquals(reason, state.get("decision_reason"));
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        fixture.affiliationId()
                ),
                "A rejection must preserve the attempts used in the active cycle."
        );

        var auditHistory = adminService.getAuditHistory(
                adminId,
                fixture.verificationRecordId(),
                0,
                20
        );

        assertEquals(1, auditHistory.totalElements());
        assertEquals(
                AffiliationVerificationAuditEventType.DECISION_REJECTED,
                auditHistory.items().get(0).eventType()
        );
        assertEquals(reason, auditHistory.items().get(0).reason());
        assertEquals(adminId, auditHistory.items().get(0).actorUserId());
    }

    // ==========================================
    // TEST 5: SUCCESSFUL EMAIL DELIVERY MARKS OUTBOX SENT
    // ==========================================

    @Test
    void successfulDecisionEmailDeliveryMarksOutboxAsSent() {
        UUID adminId = createAdmin();
        Fixture fixture = createPendingDiuStudentAffiliation();
        uploadDocument(fixture);

        String reason = "DIU affiliation details were successfully verified.";

        adminService.decide(
                adminId,
                fixture.verificationRecordId(),
                new AdminAffiliationVerificationDecisionRequest(
                        AdminAffiliationVerificationDecision.APPROVE,
                        reason
                )
        );

        AffiliationVerificationEmailOutbox queuedEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        notificationService.dispatchNotification(queuedEmail.getId());

        AffiliationVerificationEmailOutbox deliveredEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        assertEquals(NotificationDeliveryStatus.SENT, deliveredEmail.getDeliveryStatus());
        assertEquals(1, deliveredEmail.getAttemptCount());
        assertNotNull(deliveredEmail.getSentAt());
        assertNull(deliveredEmail.getLastError());

        verify(notificationEmailService).sendAffiliationVerificationDecisionEmail(
                eq(deliveredEmail.getRecipientEmail()),
                eq(deliveredEmail.getRecipientUsername()),
                eq(deliveredEmail.getInstitutionName()),
                eq(deliveredEmail.getAffiliationType()),
                eq(VerificationStatus.VERIFIED),
                eq(reason),
                eq(deliveredEmail.getReviewedAt())
        );
    }

    // ==========================================
    // TEST 6: EMAIL FAILURE IS RETRIED WITHOUT ROLLING BACK DECISION
    // ==========================================

    @Test
    void failedDecisionEmailDeliveryIsRetriedAndDoesNotUndoDecision() {
        UUID adminId = createAdmin();
        Fixture fixture = createPendingDiuStudentAffiliation();
        uploadDocument(fixture);

        String reason = "The submitted ID-card image is not sufficiently clear.";

        adminService.decide(
                adminId,
                fixture.verificationRecordId(),
                new AdminAffiliationVerificationDecisionRequest(
                        AdminAffiliationVerificationDecision.REJECT,
                        reason
                )
        );

        AffiliationVerificationEmailOutbox queuedEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        doThrow(new IllegalStateException("Simulated SMTP outage"))
                .when(notificationEmailService)
                .sendAffiliationVerificationDecisionEmail(
                        any(), any(), any(), any(), any(), any(), any()
                );

        notificationService.dispatchNotification(queuedEmail.getId());

        verify(notificationEmailService).sendAffiliationVerificationDecisionEmail(
                eq(queuedEmail.getRecipientEmail()),
                eq(queuedEmail.getRecipientUsername()),
                eq(queuedEmail.getInstitutionName()),
                eq(queuedEmail.getAffiliationType()),
                eq(VerificationStatus.REJECTED),
                eq(reason),
                eq(queuedEmail.getReviewedAt())
        );

        AffiliationVerificationEmailOutbox retryableEmail =
                notificationOutboxRepository
                        .findByVerificationRecord_Id(fixture.verificationRecordId())
                        .orElseThrow();

        assertEquals(NotificationDeliveryStatus.PENDING, retryableEmail.getDeliveryStatus());
        assertEquals(1, retryableEmail.getAttemptCount());
        assertTrue(retryableEmail.getNextAttemptAt().isAfter(Instant.now()));
        assertEquals(
                "IllegalStateException: Email delivery failed.",
                retryableEmail.getLastError()
        );

        Map<String, Object> decisionState = readDecisionState(
                fixture.verificationRecordId()
        );
        assertEquals("REJECTED", decisionState.get("verification_status"));
        assertEquals("REJECTED", decisionState.get("affiliation_status"));
    }

    // ==========================================
    // TEST 7: USER WITHOUT ADMIN ROLE IS DENIED
    // ==========================================

    @Test
    void ordinaryUserCannotReadAdminQueue() {
        UUID ordinaryUserId = createOrdinaryUser();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.getPendingQueue(
                        ordinaryUserId,
                        0,
                        20
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // TEST 8: ORDINARY USER CANNOT READ AUDIT HISTORY
    // ==========================================

    @Test
    void ordinaryUserCannotReadAdminAuditHistory() {
        UUID ordinaryUserId = createOrdinaryUser();
        Fixture fixture = createPendingDiuStudentAffiliation();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.getAuditHistory(
                        ordinaryUserId,
                        fixture.verificationRecordId(),
                        0,
                        20
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    // ==========================================
    // TEST 9: REVOKED ADMIN ROLE IS DENIED
    // ==========================================

    @Test
    void removedAdminRoleImmediatelyRevokesServiceAuthorization() {
        UUID adminId = createAdmin();

        revokeAdminRole(adminId);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.getPendingQueue(
                        adminId,
                        0,
                        20
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // TEST 10: ADMIN CANNOT REVIEW OWN AFFILIATION
    // ==========================================

    @Test
    void adminCannotApproveTheirOwnAffiliation() {
        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        // Give the document owner the ADMIN role for this test.

        grantAdminRole(fixture.userId());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.decide(
                        fixture.userId(),
                        fixture.verificationRecordId(),
                        new AdminAffiliationVerificationDecisionRequest(
                                AdminAffiliationVerificationDecision.APPROVE,
                                "I reviewed my own ID card submission."
                        )
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        Map<String, Object> state = readDecisionState(
                fixture.verificationRecordId()
        );

        assertEquals("PENDING", state.get("verification_status"));
        assertEquals("PENDING", state.get("affiliation_status"));
        assertNull(state.get("reviewer_id"));
        assertNull(state.get("reviewed_at"));
    }

    // ==========================================
    // TEST 11: DECIDED REQUEST CANNOT BE REVIEWED AGAIN
    // ==========================================

    @Test
    void alreadyDecidedRequestCannotBeReviewedAgain() {
        UUID adminId = createAdmin();

        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        adminService.decide(
                adminId,
                fixture.verificationRecordId(),
                new AdminAffiliationVerificationDecisionRequest(
                        AdminAffiliationVerificationDecision.APPROVE,
                        "The submitted ID card matches the affiliation."
                )
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.decide(
                        adminId,
                        fixture.verificationRecordId(),
                        new AdminAffiliationVerificationDecisionRequest(
                                AdminAffiliationVerificationDecision.REJECT,
                                "Attempted second decision for the same request."
                        )
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        Map<String, Object> state = readDecisionState(
                fixture.verificationRecordId()
        );

        assertEquals("VERIFIED", state.get("verification_status"));
        assertEquals("VERIFIED", state.get("affiliation_status"));
    }

    // ==========================================
    // TEST 12: INVALID REASON DOES NOT CHANGE STATUS
    // ==========================================

    @Test
    void invalidDecisionReasonIsRejected() {
        UUID adminId = createAdmin();

        Fixture fixture =
                createPendingDiuStudentAffiliation();

        uploadDocument(fixture);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> adminService.decide(
                        adminId,
                        fixture.verificationRecordId(),
                        new AdminAffiliationVerificationDecisionRequest(
                                AdminAffiliationVerificationDecision.REJECT,
                                "bad"
                        )
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        Map<String, Object> state = readDecisionState(
                fixture.verificationRecordId()
        );

        assertEquals("PENDING", state.get("verification_status"));
        assertEquals("PENDING", state.get("affiliation_status"));
        assertNull(state.get("reviewer_id"));
        assertNull(state.get("reviewed_at"));
    }

    // ==========================================
    // CREATE PENDING DIU STUDENT FIXTURE
    // ==========================================

    private Fixture createPendingDiuStudentAffiliation() {
        return transactionTemplate.execute(status -> {
            String uniqueId = UUID.randomUUID()
                    .toString()
                    .replace("-", "");

            User user = new User();

            user.setUsername("st" + uniqueId.substring(0, 20));

            user.setEmail(
                    testEmailPrefix
                            + "-student-"
                            + uniqueId
                            + "@integration.researchconnect.test"
            );

            user.setPasswordHash("integration-test-password-hash");
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEmailVerifiedAt(Instant.now());

            entityManager.persist(user);
            entityManager.flush();

            Affiliation affiliation = new Affiliation();

            affiliation.setUser(user);
            affiliation.setInstitutionCode("DIU");

            affiliation.setInstitutionName(
                    "Daffodil International University"
            );

            affiliation.setDepartmentName(
                    "Computer Science and Engineering"
            );

            affiliation.setProgramName("BSc in CSE");

            affiliation.setAffiliationType(AffiliationType.STUDENT);

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.PENDING
            );

            affiliation.setCurrent(true);
            affiliation.setSubmittedAt(Instant.now());

            entityManager.persist(affiliation);
            entityManager.flush();

            VerificationRecord record = new VerificationRecord();

            record.setUser(user);
            record.setAffiliation(affiliation);

            record.setClaimType(
                    VerificationClaimType.STUDENT_AFFILIATION
            );

            record.setVerificationMethod(EMAIL_OWNERSHIP_OTP);
            record.setStatus(VerificationStatus.PENDING);

            entityManager.persist(record);
            entityManager.flush();

            return new Fixture(
                    user.getId(),
                    affiliation.getId(),
                    record.getId()
            );
        });
    }

    // ==========================================
    // CREATE AN ACTIVE ADMIN
    // ==========================================

    private UUID createAdmin() {
        return transactionTemplate.execute(status -> {
            User admin = createUserEntity("admin");

            Role role = entityManager.find(Role.class, "ADMIN");

            assertNotNull(
                    role,
                    "ADMIN role must exist from the database migration."
            );

            UserRole userRole = new UserRole();

            userRole.setId(
                    new UserRoleId(
                            admin.getId(),
                            role.getCode()
                    )
            );

            userRole.setUser(admin);
            userRole.setRole(role);

            entityManager.persist(userRole);
            entityManager.flush();

            return admin.getId();
        });
    }

    private UUID createOrdinaryUser() {
        return transactionTemplate.execute(status -> {
            User user = createUserEntity("ordinary");
            entityManager.flush();
            return user.getId();
        });
    }

    private User createUserEntity(String purpose) {
        String uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        User user = new User();

        user.setUsername(
                "u" + uniqueId.substring(0, 20)
        );

        user.setEmail(
                testEmailPrefix
                        + "-" + purpose + "-"
                        + uniqueId
                        + "@integration.researchconnect.test"
        );

        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());

        entityManager.persist(user);
        entityManager.flush();

        return user;
    }

    // ==========================================
    // GRANT / REVOKE ADMIN ROLE FOR TESTS
    // ==========================================

    private void grantAdminRole(UUID userId) {
        transactionTemplate.executeWithoutResult(status -> {
            User user = entityManager.find(User.class, userId);

            Role role = entityManager.find(Role.class, "ADMIN");

            assertNotNull(user);
            assertNotNull(role);

            UserRoleId id = new UserRoleId(
                    userId,
                    role.getCode()
            );

            if (entityManager.find(UserRole.class, id) != null) {
                return;
            }

            UserRole userRole = new UserRole();

            userRole.setId(id);
            userRole.setUser(user);
            userRole.setRole(role);

            entityManager.persist(userRole);
            entityManager.flush();
        });
    }

    private void revokeAdminRole(UUID userId) {
        transactionTemplate.executeWithoutResult(status -> {
            UserRoleId id = new UserRoleId(userId, "ADMIN");

            UserRole userRole =
                    entityManager.find(UserRole.class, id);

            assertNotNull(userRole);

            entityManager.remove(userRole);
            entityManager.flush();
        });
    }

    // ==========================================
    // UPLOAD A VALID TEST ID CARD
    // ==========================================

    private void uploadDocument(Fixture fixture) {
        uploadService.uploadDocument(
                fixture.userId(),
                fixture.affiliationId(),
                createValidPng()
        );
    }

    private MockMultipartFile createValidPng() {
        BufferedImage image = new BufferedImage(
                320,
                200,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        try {
            boolean written = ImageIO.write(
                    image,
                    "png",
                    output
            );

            if (!written) {
                throw new IllegalStateException(
                        "Unable to create test PNG image."
                );
            }

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to create test PNG image.",
                    exception
            );
        }

        return new MockMultipartFile(
                "file",
                "test-diu-id.png",
                "image/png",
                output.toByteArray()
        );
    }

    // ==========================================
    // READ FINAL DATABASE DECISION STATE
    // ==========================================

    private Map<String, Object> readDecisionState(
            UUID verificationRecordId
    ) {
        return jdbcTemplate.queryForMap(
                """
                SELECT
                    vr.status AS verification_status,
                    vr.verification_method,
                    vr.reviewer_id,
                    vr.reviewed_at,
                    vr.decision_reason,
                    a.verification_status AS affiliation_status,
                    a.verified_by,
                    a.verified_at
                FROM verification_records vr
                JOIN affiliations a ON a.id = vr.affiliation_id
                WHERE vr.id = ?
                """,
                verificationRecordId
        );
    }

    // ==========================================
    // TEMPORARY STORAGE HELPERS
    // ==========================================

    private static void createTestStorageDirectory() {
        try {
            Files.createDirectories(TEST_STORAGE_DIRECTORY);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to create Admin test storage.",
                    exception
            );
        }
    }

    private void clearStorageFiles() {
        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return;
        }

        try (Stream<Path> files =
                     Files.list(TEST_STORAGE_DIRECTORY)) {

            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }

        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to clear Admin test storage.",
                    exception
            );
        }
    }

    private record Fixture(
            UUID userId,
            UUID affiliationId,
            UUID verificationRecordId
    ) {
    }
}