package com.researchconnect.service.impl;

import com.researchconnect.dto.AffiliationResponse;
import com.researchconnect.dto.AffiliationUpdateRequest;
import com.researchconnect.dto.AffiliationVerificationDocumentUploadResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.User;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import com.researchconnect.service.AffiliationService;
import com.researchconnect.service.AffiliationVerificationDocumentUploadService;
import com.researchconnect.service.RateLimitDigestService;
import com.researchconnect.service.RateLimitService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AffiliationVerificationDocumentUploadIntegrationTest {

    private static final String DIU_CODE = "DIU";

    private static final String EMAIL_OWNERSHIP_OTP =
            "EMAIL_OWNERSHIP_OTP";

    private static final String ID_CARD_SUBMITTED =
            "ID_CARD_SUBMITTED";

    private static final String ADMIN_ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    /*
     * Isolated temporary directory.
     * These tests never access the real private-document directory.
     */

    private static final Path TEST_STORAGE_DIRECTORY =
            Path.of(
                    System.getProperty("java.io.tmpdir"),
                    "researchconnect-upload-it-" + UUID.randomUUID()
            ).toAbsolutePath().normalize();

    @DynamicPropertySource
    static void configurePrivateStorage(DynamicPropertyRegistry registry) {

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
    private AffiliationVerificationDocumentUploadService uploadService;

    @Autowired
    private AffiliationService affiliationService;

    @Autowired
    private PrivateVerificationDocumentStorageService storageService;

    @Autowired
    private AffiliationVerificationDocumentRepository documentRepository;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private RateLimitDigestService rateLimitDigestService;

    private TransactionTemplate transactionTemplate;

    private String testEmailPrefix;

    // ==========================================
    // TEST DATABASE AND STORAGE SETUP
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
                "Integration tests must never run against the development database."
        );

        testEmailPrefix = "upload-it-" + UUID.randomUUID();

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
                    testEmailPrefix + "-%@integration.researchconnect.test";

            /*
             * Rate-limit buckets deliberately have no user foreign key.
             * Remove the test users' HMAC-keyed buckets before deleting the
             * fixtures so tests leave no persistent abuse counters behind.
             */
            clearRateLimitBucketsForTestUsers(emailPattern);

            /*
             * Foreign-key-safe cleanup order.
             */

            jdbcTemplate.update(
                    """
                    DELETE FROM verification_documents
                    WHERE uploaded_by_user_id IN (
                        SELECT id
                        FROM users
                        WHERE email LIKE ?
                    )
                    OR verification_record_id IN (
                        SELECT id
                        FROM verification_records
                        WHERE user_id IN (
                            SELECT id
                            FROM users
                            WHERE email LIKE ?
                        )
                    )
                    """,
                    emailPattern,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM verification_records
                    WHERE user_id IN (
                        SELECT id
                        FROM users
                        WHERE email LIKE ?
                    )
                    """,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM affiliations
                    WHERE user_id IN (
                        SELECT id
                        FROM users
                        WHERE email LIKE ?
                    )
                    """,
                    emailPattern
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM users
                    WHERE email LIKE ?
                    """,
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
                    "Unable to remove integration test storage directory.",
                    exception
            );
        }
    }

    // ==========================================
    // TEST 1: SUCCESSFUL DOCUMENT UPLOAD
    // ==========================================

    @Test
    void successfulUploadStoresPrivateImageAndKeepsAffiliationPending() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        AffiliationVerificationDocumentUploadResponse response =
                uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                );

        assertNotNull(response);

        assertEquals(
                fixture.affiliationId(),
                response.affiliationId()
        );

        assertEquals(
                fixture.verificationRecordId(),
                response.verificationRecordId()
        );

        assertNotNull(response.documentId());

        assertEquals(
                "image/png",
                response.contentType()
        );

        assertTrue(response.fileSizeBytes() > 0);

        assertEquals(
                VerificationStatus.PENDING,
                response.verificationStatus()
        );

        assertNotNull(response.uploadedAt());

        PersistedState state = readPersistedState(fixture);

        assertEquals(
                ID_CARD_SUBMITTED,
                state.verificationMethod()
        );

        assertEquals(
                VerificationStatus.PENDING,
                state.verificationStatus()
        );

        assertEquals(
                AffiliationVerificationStatus.PENDING,
                state.affiliationStatus()
        );

        assertNotNull(state.documentId());

        assertEquals(
                response.documentId(),
                state.documentId()
        );

        assertEquals(
                fixture.userId(),
                state.uploadedByUserId()
        );

        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        fixture.affiliationId()
                )
        );

        assertEquals(
                "image/png",
                state.contentType()
        );

        assertNotNull(state.storageKey());
        assertNotNull(state.sha256Hex());

        byte[] storedImage = storageService.read(
                state.storageKey(),
                state.contentType(),
                state.sha256Hex()
        );

        assertTrue(storedImage.length > 0);

        assertEquals(
                1,
                countStoredFiles(),
                "One successful upload should create exactly one private image file."
        );
    }

    // ==========================================
    // TEST 2: PREVENT CROSS-USER UPLOAD
    // ==========================================

    @Test
    void anotherUserCannotUploadDocumentForSomeoneElsesAffiliation() {

        Fixture owner = createPendingDiuStudentAffiliation();

        Fixture attacker = createPendingDiuStudentAffiliation();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        attacker.userId(),
                        owner.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        PersistedState state = readPersistedState(owner);

        assertEquals(
                EMAIL_OWNERSHIP_OTP,
                state.verificationMethod()
        );

        assertNull(state.documentId());

        assertEquals(
                0,
                countStoredFiles(),
                "An unauthorized upload must not create a private file."
        );
    }

    // ==========================================
    // TEST 3: REJECT INVALID IMAGE CONTENT
    // ==========================================

    @Test
    void invalidImageContentIsRejectedWithoutCreatingMetadataOrFile() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        MockMultipartFile invalidImage =
                new MockMultipartFile(
                        "file",
                        "not-a-real-id-card.png",
                        "image/png",
                        "This is not a PNG image.".getBytes()
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        invalidImage
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        PersistedState state = readPersistedState(fixture);

        assertEquals(
                EMAIL_OWNERSHIP_OTP,
                state.verificationMethod()
        );

        assertEquals(
                VerificationStatus.PENDING,
                state.verificationStatus()
        );

        assertNull(state.documentId());

        assertEquals(
                0,
                countStoredFiles(),
                "An invalid image must never be stored."
        );
    }

    // ==========================================
    // TEST 4: PREVENT DUPLICATE DOCUMENT UPLOAD
    // ==========================================

    @Test
    void secondUploadForTheSameVerificationRequestIsRejected() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        uploadService.uploadDocument(
                fixture.userId(),
                fixture.affiliationId(),
                createValidPng()
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        PersistedState state = readPersistedState(fixture);

        assertEquals(
                ID_CARD_SUBMITTED,
                state.verificationMethod()
        );

        assertEquals(
                VerificationStatus.PENDING,
                state.verificationStatus()
        );

        assertNotNull(state.documentId());

        assertEquals(
                1,
                countStoredFiles(),
                "A repeated upload must not create another private image."
        );

        assertEquals(
                1,
                countDocuments(fixture.verificationRecordId())
        );
    }

    // ==========================================
    // TEST 5: CLEAN UP IMAGE AFTER DB ROLLBACK
    // ==========================================

    @Test
    void databaseRollbackAlsoRemovesPreviouslyStoredImage() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        AtomicReference<AffiliationVerificationDocumentUploadResponse>
                responseReference = new AtomicReference<>();

        /*
         * Start an outer database transaction.
         *
         * The upload service joins this transaction.
         *
         * We deliberately mark the outer transaction
         * for rollback after a successful upload.
         *
         * The registered transaction synchronization
         * must remove the physical image afterwards.
         */

        transactionTemplate.executeWithoutResult(status -> {

            AffiliationVerificationDocumentUploadResponse response =
                    uploadService.uploadDocument(
                            fixture.userId(),
                            fixture.affiliationId(),
                            createValidPng()
                    );

            responseReference.set(response);

            assertEquals(
                    1,
                    countStoredFiles(),
                    "Image should exist before the outer transaction rolls back."
            );

            status.setRollbackOnly();
        });

        assertNotNull(
                responseReference.get(),
                "Upload should have succeeded before rollback."
        );

        assertEquals(
                0,
                countStoredFiles(),
                "Rollback must remove the physical image file."
        );

        PersistedState state = readPersistedState(fixture);

        assertEquals(
                EMAIL_OWNERSHIP_OTP,
                state.verificationMethod(),
                "The verification method update must also roll back."
        );

        assertEquals(
                VerificationStatus.PENDING,
                state.verificationStatus()
        );

        assertEquals(
                AffiliationVerificationStatus.PENDING,
                state.affiliationStatus()
        );

        assertNull(
                state.documentId(),
                "Document metadata must not survive database rollback."
        );

        assertEquals(
                0,
                countDocuments(fixture.verificationRecordId())
        );

        // Abuse-prevention counters are committed in REQUIRES_NEW transactions
        // and therefore survive a failed image/database transaction.
        assertEquals(
                1,
                countRateLimitRequests(
                        RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                        fixture.userId()
                )
        );
        assertEquals(
                1,
                countRateLimitRequests(
                        RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY,
                        fixture.userId()
                )
        );
    }

    // ==========================================
    // TEST 6: RESUBMIT AFTER ADMIN REJECTION
    // ==========================================

    @Test
    void rejectedAffiliationCanResubmitWithANewVerificationAttempt() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        AffiliationVerificationDocumentUploadResponse firstUpload =
                uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                );

        String rejectionReason =
                "The uploaded ID-card image is blurry. Please submit a clearer photo.";

        UUID reviewerId = rejectAttemptAsAdmin(
                fixture,
                rejectionReason
        );

        AffiliationResponse rejectedAffiliation =
                affiliationService.getMyAffiliations(fixture.userId())
                        .stream()
                        .filter(item -> item.id().equals(fixture.affiliationId()))
                        .findFirst()
                        .orElseThrow();

        assertEquals(
                AffiliationVerificationStatus.REJECTED,
                rejectedAffiliation.verificationStatus()
        );
        assertEquals(
                rejectionReason,
                rejectedAffiliation.latestDecisionReason()
        );
        assertTrue(rejectedAffiliation.canResubmitVerification());
        assertNotNull(rejectedAffiliation.latestReviewedAt());

        AffiliationVerificationDocumentUploadResponse secondUpload =
                uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                );

        assertNotEquals(
                firstUpload.verificationRecordId(),
                secondUpload.verificationRecordId(),
                "A resubmission must create a new verification record."
        );
        assertNotEquals(
                firstUpload.documentId(),
                secondUpload.documentId(),
                "A resubmission must create new document metadata."
        );
        assertEquals(
                VerificationStatus.PENDING,
                secondUpload.verificationStatus()
        );

        assertEquals(
                "REJECTED",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM verification_records WHERE id = ?",
                        String.class,
                        firstUpload.verificationRecordId()
                )
        );
        assertEquals(
                ADMIN_ID_CARD_REVIEW,
                jdbcTemplate.queryForObject(
                        "SELECT verification_method FROM verification_records WHERE id = ?",
                        String.class,
                        firstUpload.verificationRecordId()
                )
        );
        assertEquals(
                rejectionReason,
                jdbcTemplate.queryForObject(
                        "SELECT decision_reason FROM verification_records WHERE id = ?",
                        String.class,
                        firstUpload.verificationRecordId()
                )
        );
        assertEquals(
                reviewerId,
                jdbcTemplate.queryForObject(
                        "SELECT reviewer_id FROM verification_records WHERE id = ?",
                        UUID.class,
                        firstUpload.verificationRecordId()
                )
        );

        assertEquals(
                "PENDING",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM verification_records WHERE id = ?",
                        String.class,
                        secondUpload.verificationRecordId()
                )
        );
        assertEquals(
                ID_CARD_SUBMITTED,
                jdbcTemplate.queryForObject(
                        "SELECT verification_method FROM verification_records WHERE id = ?",
                        String.class,
                        secondUpload.verificationRecordId()
                )
        );
        assertEquals(
                "PENDING",
                jdbcTemplate.queryForObject(
                        "SELECT verification_status FROM affiliations WHERE id = ?",
                        String.class,
                        fixture.affiliationId()
                )
        );

        // The previous attempt and its private image are retained as history.
        assertEquals(1, countDocuments(firstUpload.verificationRecordId()));
        assertEquals(1, countDocuments(secondUpload.verificationRecordId()));
        assertEquals(2, countStoredFiles());

        AffiliationResponse pendingAffiliation =
                affiliationService.getMyAffiliations(fixture.userId())
                        .stream()
                        .filter(item -> item.id().equals(fixture.affiliationId()))
                        .findFirst()
                        .orElseThrow();

        assertEquals(
                AffiliationVerificationStatus.PENDING,
                pendingAffiliation.verificationStatus()
        );
        assertNull(pendingAffiliation.latestDecisionReason());
        assertFalse(pendingAffiliation.canResubmitVerification());

        // A second immediate upload cannot create another active attempt.
        ResponseStatusException duplicateUpload = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                )
        );
        assertEquals(HttpStatus.CONFLICT, duplicateUpload.getStatusCode());
        assertEquals(2, countStoredFiles());
    }

    // ==========================================
    // TEST 7: ONLY THE OWNER CAN RESUBMIT
    // ==========================================

    @Test
    void anotherUserCannotResubmitARejectedAffiliation() {

        Fixture owner = createPendingDiuStudentAffiliation();
        Fixture attacker = createPendingDiuStudentAffiliation();

        AffiliationVerificationDocumentUploadResponse firstUpload =
                uploadService.uploadDocument(
                        owner.userId(),
                        owner.affiliationId(),
                        createValidPng()
                );

        rejectAttemptAsAdmin(
                owner,
                "The ID-card image is unclear. Please provide a clearer photo."
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        attacker.userId(),
                        owner.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals(1, countDocuments(firstUpload.verificationRecordId()));
        assertEquals(1, countStoredFiles());
        assertEquals(
                "REJECTED",
                jdbcTemplate.queryForObject(
                        "SELECT verification_status FROM affiliations WHERE id = ?",
                        String.class,
                        owner.affiliationId()
                )
        );
    }

    // ==========================================
    // TEST 8: INVALID RESUBMISSION CHANGES NOTHING
    // ==========================================

    @Test
    void invalidResubmissionKeepsThePreviousRejectionAndDoesNotCreateAnAttempt() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        AffiliationVerificationDocumentUploadResponse firstUpload =
                uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                );

        String rejectionReason =
                "The submitted image is too blurry to read. Please upload a clear photo.";

        rejectAttemptAsAdmin(fixture, rejectionReason);

        MockMultipartFile invalidImage =
                new MockMultipartFile(
                        "file",
                        "not-an-image.png",
                        "image/png",
                        "This is not an image.".getBytes()
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        invalidImage
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(
                "REJECTED",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM verification_records WHERE id = ?",
                        String.class,
                        firstUpload.verificationRecordId()
                )
        );
        assertEquals(
                rejectionReason,
                jdbcTemplate.queryForObject(
                        "SELECT decision_reason FROM verification_records WHERE id = ?",
                        String.class,
                        firstUpload.verificationRecordId()
                )
        );
        assertEquals(
                "REJECTED",
                jdbcTemplate.queryForObject(
                        "SELECT verification_status FROM affiliations WHERE id = ?",
                        String.class,
                        fixture.affiliationId()
                )
        );
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM verification_records WHERE affiliation_id = ?",
                        Integer.class,
                        fixture.affiliationId()
                )
        );
        assertEquals(1, countDocuments(firstUpload.verificationRecordId()));
        assertEquals(1, countStoredFiles());
    }

    // ==========================================
    // TEST 9: REJECTED STATUS ALONE IS NOT ENOUGH
    // ==========================================

    @Test
    void resubmissionRequiresARecordedAdminIdCardRejection() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        transactionTemplate.executeWithoutResult(status -> {

            VerificationRecord record = entityManager.find(
                    VerificationRecord.class,
                    fixture.verificationRecordId()
            );
            Affiliation affiliation = entityManager.find(
                    Affiliation.class,
                    fixture.affiliationId()
            );

            record.setStatus(VerificationStatus.REJECTED);
            // Deliberately keep EMAIL_OWNERSHIP_OTP and no reviewer.
            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.REJECTED
            );

            entityManager.flush();
        });

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(0, countStoredFiles());
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM verification_records WHERE affiliation_id = ?",
                        Integer.class,
                        fixture.affiliationId()
                )
        );
    }

    // ==========================================
    // TEST 10: PER-USER HOURLY UPLOAD RATE LIMIT
    // ==========================================

    @Test
    void sixthUploadAttemptWithinOneHourIsRateLimitedPerUser() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        for (int request = 1; request <= 5; request++) {
            RateLimitService.RateLimitResult result =
                    rateLimitService.consume(
                            RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                            fixture.userId().toString()
                    );

            assertTrue(
                    result.allowed(),
                    "The first five hourly upload attempts should be allowed."
            );
        }

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(
                HttpStatus.TOO_MANY_REQUESTS,
                exception.getStatusCode()
        );

        assertEquals(0, countStoredFiles());
        assertEquals(0, countDocumentsForAffiliation(fixture.affiliationId()));

        assertEquals(
                EMAIL_OWNERSHIP_OTP,
                jdbcTemplate.queryForObject(
                        "SELECT verification_method FROM verification_records WHERE id = ?",
                        String.class,
                        fixture.verificationRecordId()
                )
        );
    }

    // ==========================================
    // TEST 11: PER-USER DAILY UPLOAD RATE LIMIT
    // ==========================================

    @Test
    void eleventhDailyUploadAttemptIsRateLimitedPerUser() {

        Fixture fixture = createPendingDiuStudentAffiliation();

        for (int request = 1; request <= 10; request++) {
            RateLimitService.RateLimitResult result =
                    rateLimitService.consume(
                            RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY,
                            fixture.userId().toString()
                    );

            assertTrue(
                    result.allowed(),
                    "The first ten daily upload attempts should be allowed."
            );
        }

        RateLimitService.RateLimitResult blocked =
                rateLimitService.consume(
                        RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY,
                        fixture.userId().toString()
                );

        assertFalse(blocked.allowed());
        assertEquals(0, countStoredFiles());
    }

    // ==========================================
    // TEST 12: LIFETIME DOCUMENT ATTEMPT CAP
    // ==========================================

    @Test
    void affiliationCannotReceiveMoreThanFiveIdCardSubmissions() {

        Fixture fixture = createPendingDiuStudentAffiliation();
        UUID currentVerificationRecordId = fixture.verificationRecordId();

        // The first upload plus four resubmissions are allowed. Every attempt
        // is then rejected to make the next resubmission eligible.
        for (int attempt = 1; attempt <= 5; attempt++) {

            AffiliationVerificationDocumentUploadResponse uploadResponse =
                    uploadService.uploadDocument(
                            fixture.userId(),
                            fixture.affiliationId(),
                            createValidPng()
                    );

            currentVerificationRecordId =
                    uploadResponse.verificationRecordId();

            assertEquals(
                    VerificationStatus.PENDING,
                    uploadResponse.verificationStatus()
            );

            rejectAttemptAsAdmin(
                    fixture,
                    currentVerificationRecordId,
                    "Test rejection for attempt " + attempt
                            + ". Please submit a clearer ID-card image."
            );
        }

        assertEquals(
                5,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        fixture.affiliationId()
                )
        );

        AffiliationResponse finalAffiliation =
                affiliationService.getMyAffiliations(fixture.userId())
                        .stream()
                        .filter(item -> item.id().equals(fixture.affiliationId()))
                        .findFirst()
                        .orElseThrow();

        assertEquals(
                AffiliationVerificationStatus.REJECTED,
                finalAffiliation.verificationStatus()
        );
        assertFalse(
                finalAffiliation.canResubmitVerification(),
                "Resubmission must be disabled after the fifth document attempt."
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> uploadService.uploadDocument(
                        fixture.userId(),
                        fixture.affiliationId(),
                        createValidPng()
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(5, countDocumentsForAffiliation(fixture.affiliationId()));
        assertEquals(5, countStoredFiles());
        assertEquals(5, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM verification_records WHERE affiliation_id = ?",
                Integer.class,
                fixture.affiliationId()
        ));

        // A no-op update is harmless and must not be treated as an attempt
        // to bypass the exhausted verification cycle.
        AffiliationResponse unchangedAffiliation = assertDoesNotThrow(
                () -> affiliationService.updateMyAffiliation(
                        fixture.userId(),
                        fixture.affiliationId(),
                        new AffiliationUpdateRequest(
                                "Computer Science and Engineering",
                                "BSc in CSE"
                        )
                )
        );

        assertEquals(
                AffiliationVerificationStatus.REJECTED,
                unchangedAffiliation.verificationStatus()
        );
        assertFalse(unchangedAffiliation.canResubmitVerification());

        // An actual academic-details change must be blocked after the
        // verification-cycle attempt limit has been exhausted.
        ResponseStatusException updateException = assertThrows(
                ResponseStatusException.class,
                () -> affiliationService.updateMyAffiliation(
                        fixture.userId(),
                        fixture.affiliationId(),
                        new AffiliationUpdateRequest(
                                "Electrical and Electronic Engineering",
                                "BSc in EEE"
                        )
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                updateException.getStatusCode(),
                "A user must not bypass an exhausted verification cycle by changing academic details."
        );
    }

    // ==========================================
    // TEST FIXTURE: PENDING DIU STUDENT
    // ==========================================

    private Fixture createPendingDiuStudentAffiliation() {

        return transactionTemplate.execute(status -> {

            String uniqueId = UUID.randomUUID()
                    .toString()
                    .replace("-", "");

            String username =
                    "up" + uniqueId.substring(0, 18);

            String email =
                    testEmailPrefix
                            + "-" + uniqueId
                            + "@integration.researchconnect.test";

            User user = new User();

            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash("integration-test-password-hash");
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEmailVerifiedAt(java.time.Instant.now());

            entityManager.persist(user);
            entityManager.flush();

            Affiliation affiliation = new Affiliation();

            affiliation.setUser(user);
            affiliation.setInstitutionCode(DIU_CODE);

            affiliation.setInstitutionName(
                    "Daffodil International University"
            );

            affiliation.setDepartmentName(
                    "Computer Science and Engineering"
            );

            affiliation.setProgramName("BSc in CSE");

            affiliation.setAffiliationType(
                    AffiliationType.STUDENT
            );

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.PENDING
            );

            affiliation.setCurrent(true);
            affiliation.setSubmittedAt(java.time.Instant.now());

            entityManager.persist(affiliation);
            entityManager.flush();

            VerificationRecord verificationRecord =
                    new VerificationRecord();

            verificationRecord.setUser(user);
            verificationRecord.setAffiliation(affiliation);

            verificationRecord.setClaimType(
                    VerificationClaimType.STUDENT_AFFILIATION
            );

            verificationRecord.setVerificationMethod(
                    EMAIL_OWNERSHIP_OTP
            );

            verificationRecord.setStatus(
                    VerificationStatus.PENDING
            );

            entityManager.persist(verificationRecord);
            entityManager.flush();

            return new Fixture(
                    user.getId(),
                    affiliation.getId(),
                    verificationRecord.getId()
            );
        });
    }

    // ==========================================
    // SIMULATE A COMPLETED ADMIN REJECTION
    // ==========================================

    private UUID rejectAttemptAsAdmin(
            Fixture fixture,
            String reason
    ) {
        return rejectAttemptAsAdmin(
                fixture,
                fixture.verificationRecordId(),
                reason
        );
    }

    private UUID rejectAttemptAsAdmin(
            Fixture fixture,
            UUID verificationRecordId,
            String reason
    ) {

        return transactionTemplate.execute(status -> {

            VerificationRecord record = entityManager.find(
                    VerificationRecord.class,
                    verificationRecordId
            );
            Affiliation affiliation = entityManager.find(
                    Affiliation.class,
                    fixture.affiliationId()
            );

            assertNotNull(record);
            assertNotNull(affiliation);

            String uniqueId = UUID.randomUUID()
                    .toString()
                    .replace("-", "");

            User reviewer = new User();
            reviewer.setUsername("rv" + uniqueId.substring(0, 18));
            reviewer.setEmail(
                    testEmailPrefix
                            + "-reviewer-" + uniqueId
                            + "@integration.researchconnect.test"
            );
            reviewer.setPasswordHash("integration-test-reviewer-password-hash");
            reviewer.setAccountStatus(AccountStatus.ACTIVE);
            reviewer.setEmailVerifiedAt(Instant.now());

            entityManager.persist(reviewer);
            entityManager.flush();

            record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
            record.setStatus(VerificationStatus.REJECTED);
            record.setReviewer(reviewer);
            record.setReviewedAt(Instant.now());
            record.setDecisionReason(reason);

            affiliation.setVerificationStatus(
                    AffiliationVerificationStatus.REJECTED
            );
            affiliation.setVerifiedAt(null);
            affiliation.setVerifiedBy(null);

            entityManager.flush();

            return reviewer.getId();
        });
    }

    // ==========================================
    // READ PERSISTED DATABASE STATE
    // ==========================================

    private PersistedState readPersistedState(Fixture fixture) {

        return transactionTemplate.execute(status -> {

            VerificationRecord record = entityManager.find(
                    VerificationRecord.class,
                    fixture.verificationRecordId()
            );

            Affiliation affiliation = entityManager.find(
                    Affiliation.class,
                    fixture.affiliationId()
            );

            assertNotNull(record);
            assertNotNull(affiliation);

            AffiliationVerificationDocument document =
                    documentRepository
                            .findByVerificationRecord_IdAndDeletedAtIsNull(
                                    fixture.verificationRecordId()
                            )
                            .orElse(null);

            return new PersistedState(
                    record.getVerificationMethod(),
                    record.getStatus(),
                    affiliation.getVerificationStatus(),
                    document == null ? null : document.getId(),
                    document == null ? null : document.getStorageKey(),
                    document == null ? null : document.getContentType(),
                    document == null ? null : document.getSha256Hex(),
                    document == null
                            ? null
                            : document.getUploadedBy().getId()
            );
        });
    }

    // ==========================================
    // CREATE VALID PNG IMAGE
    // ==========================================

    private MockMultipartFile createValidPng() {

        BufferedImage image = new BufferedImage(
                320,
                200,
                BufferedImage.TYPE_INT_RGB
        );

        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {

            boolean written = ImageIO.write(
                    image,
                    "png",
                    output
            );

            if (!written) {
                throw new IllegalStateException(
                        "Unable to generate integration test PNG image."
                );
            }

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to generate integration test PNG image.",
                    exception
            );
        }

        return new MockMultipartFile(
                "file",
                "diu-student-id.png",
                "image/png",
                output.toByteArray()
        );
    }

    // ==========================================
    // DATABASE AND STORAGE COUNTS
    // ==========================================

    private int countStoredFiles() {

        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return 0;
        }

        try (Stream<Path> files =
                     Files.list(TEST_STORAGE_DIRECTORY)) {

            return (int) files.count();

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to inspect integration test storage.",
                    exception
            );
        }
    }

    private int countDocuments(UUID verificationRecordId) {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM verification_documents
                WHERE verification_record_id = ?
                """,
                Integer.class,
                verificationRecordId
        );

        return count == null ? 0 : count;
    }

    private int countDocumentsForAffiliation(UUID affiliationId) {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM verification_documents vd
                JOIN verification_records vr
                  ON vr.id = vd.verification_record_id
                WHERE vr.affiliation_id = ?
                """,
                Integer.class,
                affiliationId
        );

        return count == null ? 0 : count;
    }

    private int countRateLimitRequests(
            RateLimitBucketType bucketType,
            UUID userId
    ) {

        byte[] digest = rateLimitDigestService.createDigest(
                bucketType,
                userId.toString()
        );

        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT request_count FROM rate_limit_buckets WHERE bucket_type = ? AND subject_digest = ?",
                    Integer.class,
                    bucketType.name(),
                    digest
            );

            return count == null ? 0 : count;

        } finally {
            Arrays.fill(digest, (byte) 0);
        }
    }

    private void clearRateLimitBucketsForTestUsers(String emailPattern) {

        List<UUID> userIds = jdbcTemplate.query(
                "SELECT id FROM users WHERE email LIKE ?",
                (resultSet, rowNumber) -> UUID.fromString(
                        resultSet.getString("id")
                ),
                emailPattern
        );

        List<RateLimitBucketType> uploadBucketTypes = List.of(
                RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY
        );

        for (UUID userId : userIds) {
            for (RateLimitBucketType bucketType : uploadBucketTypes) {

                byte[] digest = rateLimitDigestService.createDigest(
                        bucketType,
                        userId.toString()
                );

                try {
                    jdbcTemplate.update(
                            "DELETE FROM rate_limit_buckets WHERE bucket_type = ? AND subject_digest = ?",
                            bucketType.name(),
                            digest
                    );
                } finally {
                    Arrays.fill(digest, (byte) 0);
                }
            }
        }
    }

    // ==========================================
    // TEMPORARY STORAGE HELPERS
    // ==========================================

    private static void createTestStorageDirectory() {

        try {

            Files.createDirectories(TEST_STORAGE_DIRECTORY);

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to create integration test storage.",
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
                    "Unable to clear integration test storage.",
                    exception
            );
        }
    }

    // ==========================================
    // TEST DATA RECORDS
    // ==========================================

    private record Fixture(
            UUID userId,
            UUID affiliationId,
            UUID verificationRecordId
    ) {
    }

    private record PersistedState(
            String verificationMethod,
            VerificationStatus verificationStatus,
            AffiliationVerificationStatus affiliationStatus,
            UUID documentId,
            UUID storageKey,
            String contentType,
            String sha256Hex,
            UUID uploadedByUserId
    ) {
    }
}
