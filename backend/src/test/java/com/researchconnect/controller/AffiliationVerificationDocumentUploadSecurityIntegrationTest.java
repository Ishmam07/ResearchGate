package com.researchconnect.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.RateLimitBucketType;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.service.RateLimitDigestService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP-level security tests for the private affiliation ID-card upload flow.
 *
 * These tests use the real login and CSRF endpoints, authenticated HTTP
 * sessions, multipart requests, PostgreSQL and an isolated private storage
 * directory. They never use the development database or real ID-card images.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AffiliationVerificationDocumentUploadSecurityIntegrationTest {

    private static final String LOGIN_URL = "/api/v1/auth/login";
    private static final String CSRF_URL = "/api/v1/auth/csrf";
    private static final String AFFILIATIONS_URL = "/api/v1/profiles/me/affiliations";
    private static final String ADMIN_BASE_URL = "/api/v1/admin/affiliation-verifications";
    private static final String TEST_PASSWORD = "ResearchConnect-HTTP-Test-2026!";
    private static final String EMAIL_OWNERSHIP_OTP = "EMAIL_OWNERSHIP_OTP";

    private static final Path TEST_STORAGE_DIRECTORY =
            Path.of(
                    System.getProperty("java.io.tmpdir"),
                    "researchconnect-affiliation-upload-http-it-" + UUID.randomUUID()
            ).toAbsolutePath().normalize();

    @DynamicPropertySource
    static void configurePrivateStorage(DynamicPropertyRegistry registry) {
        registry.add(
                "researchconnect.storage.private-document-directory",
                () -> TEST_STORAGE_DIRECTORY.toString()
        );
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RateLimitDigestService rateLimitDigestService;

    @PersistenceContext
    private EntityManager entityManager;

    private TransactionTemplate transactionTemplate;
    private String testEmailPrefix;

    @BeforeEach
    void setUp() throws IOException {
        transactionTemplate = new TransactionTemplate(transactionManager);

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "researchconnect_test",
                databaseName,
                "HTTP upload security tests must never use the development database."
        );

        testEmailPrefix = "aff-upload-http-it-" + UUID.randomUUID();
        Files.createDirectories(TEST_STORAGE_DIRECTORY);
        clearTestStorage();
    }

    @AfterEach
    void cleanUp() {
        if (testEmailPrefix == null) {
            return;
        }

        String emailPattern = testEmailPrefix + "-%@integration.researchconnect.test";
        List<UUID> userIds = jdbcTemplate.query(
                "SELECT id FROM users WHERE email LIKE ?",
                (resultSet, rowNumber) -> resultSet.getObject("id", UUID.class),
                emailPattern
        );

        // Rate-limit buckets intentionally do not have user foreign keys.
        deleteUploadRateLimitBuckets(userIds);

        // Audit rows reference both actor and document and must be removed first.
        jdbcTemplate.update(
                """
                DELETE FROM affiliation_verification_audit_events
                WHERE actor_user_id IN (
                    SELECT id FROM users WHERE email LIKE ?
                )
                OR verification_record_id IN (
                    SELECT id FROM verification_records
                    WHERE user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                )
                """,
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
                    SELECT id FROM verification_records
                    WHERE user_id IN (
                        SELECT id FROM users WHERE email LIKE ?
                    )
                )
                """,
                emailPattern,
                emailPattern
        );

        jdbcTemplate.update(
                "DELETE FROM verification_records WHERE user_id IN (SELECT id FROM users WHERE email LIKE ?)",
                emailPattern
        );
        jdbcTemplate.update(
                "DELETE FROM affiliations WHERE user_id IN (SELECT id FROM users WHERE email LIKE ?)",
                emailPattern
        );
        jdbcTemplate.update(
                "DELETE FROM users WHERE email LIKE ?",
                emailPattern
        );

        clearTestStorage();
    }

    @AfterAll
    static void removeTemporaryStorageDirectory() {
        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(TEST_STORAGE_DIRECTORY)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Unable to remove HTTP upload security test storage.",
                    exception
            );
        }
    }

    @Test
    void unauthenticatedRequestCannotUploadMultipartDocument() throws Exception {
        UUID unknownAffiliationId = UUID.randomUUID();

        CsrfSession anonymousCsrf = fetchCsrf(null);

        mockMvc.perform(
                        multipart(uploadUrl(unknownAffiliationId))
                                .file(createValidPng())
                                .session(anonymousCsrf.session())
                                .header(anonymousCsrf.headerName(), anonymousCsrf.token())
                )
                .andExpect(status().is4xxClientError());

        assertEquals(0, countStoredFiles());
    }

    @Test
    void authenticatedUploadWithoutCsrfTokenIsRejectedBeforeProcessing() throws Exception {
        TestAccount student = createAccount(false);
        AffiliationFixture affiliation = createPendingAffiliation(student);
        MockHttpSession studentSession = login(student);

        mockMvc.perform(
                        multipart(uploadUrl(affiliation.affiliationId()))
                                .file(createValidPng())
                                .session(studentSession)
                )
                .andExpect(status().isForbidden());

        assertEquals(0, countDocumentsForAffiliation(affiliation.affiliationId()));
        assertEquals(0, countStoredFiles());
        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        affiliation.affiliationId()
                )
        );
    }

    @Test
    void authenticatedOwnerCanUploadMultipartDocumentWithSessionAndCsrf() throws Exception {
        TestAccount student = createAccount(false);
        AffiliationFixture affiliation = createPendingAffiliation(student);
        MockHttpSession studentSession = login(student);
        CsrfSession csrf = fetchCsrf(studentSession);

        MvcResult uploadResult = mockMvc.perform(
                        multipart(uploadUrl(affiliation.affiliationId()))
                                .file(createValidPng())
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.affiliationId").value(affiliation.affiliationId().toString()))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andReturn();

        JsonNode response = objectMapper.readTree(
                uploadResult.getResponse().getContentAsString()
        );
        UUID verificationRecordId = UUID.fromString(
                response.get("verificationRecordId").asText()
        );
        UUID documentId = UUID.fromString(response.get("documentId").asText());

        assertEquals(affiliation.initialVerificationRecordId(), verificationRecordId);
        assertEquals(1, countDocuments(verificationRecordId));
        assertEquals(1, countStoredFiles());
        assertEquals(
                1,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        affiliation.affiliationId()
                )
        );
        assertEquals(
                "ID_CARD_SUBMITTED",
                jdbcTemplate.queryForObject(
                        "SELECT verification_method FROM verification_records WHERE id = ?",
                        String.class,
                        verificationRecordId
                )
        );
        assertTrue(documentExists(documentId));
    }

    @Test
    void anotherAuthenticatedUserCannotUploadForSomeoneElsesAffiliation() throws Exception {
        TestAccount owner = createAccount(false);
        TestAccount attacker = createAccount(false);
        AffiliationFixture ownersAffiliation = createPendingAffiliation(owner);
        MockHttpSession attackerSession = login(attacker);
        CsrfSession csrf = fetchCsrf(attackerSession);

        mockMvc.perform(
                        multipart(uploadUrl(ownersAffiliation.affiliationId()))
                                .file(createValidPng())
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                )
                .andExpect(status().isNotFound());

        assertEquals(0, countDocumentsForAffiliation(ownersAffiliation.affiliationId()));
        assertEquals(0, countStoredFiles());
        assertEquals(
                0,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        ownersAffiliation.affiliationId()
                )
        );
    }

    @Test
    void realHttpFlowAllowsOwnerToResubmitOnlyAfterAdminRejection() throws Exception {
        TestAccount student = createAccount(false);
        TestAccount admin = createAccount(true);
        AffiliationFixture affiliation = createPendingAffiliation(student);

        // First submission: authenticated Student + real session + CSRF + multipart.
        MockHttpSession studentSession = login(student);
        CsrfSession studentCsrf = fetchCsrf(studentSession);

        MvcResult firstUploadResult = mockMvc.perform(
                        multipart(uploadUrl(affiliation.affiliationId()))
                                .file(createValidPng())
                                .session(studentCsrf.session())
                                .header(studentCsrf.headerName(), studentCsrf.token())
                )
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode firstUpload = objectMapper.readTree(
                firstUploadResult.getResponse().getContentAsString()
        );
        UUID firstVerificationRecordId = UUID.fromString(
                firstUpload.get("verificationRecordId").asText()
        );

        // Admin views the private image; this must create a DOCUMENT_VIEWED audit event.
        MockHttpSession adminSession = login(admin);

        mockMvc.perform(
                        get(ADMIN_BASE_URL + "/" + firstVerificationRecordId + "/document")
                                .session(adminSession)
                )
                .andExpect(status().isOk())
                .andExpect(result -> assertEquals(
                        MediaType.parseMediaType("image/png"),
                        result.getResponse().getContentType() == null
                                ? null
                                : MediaType.parseMediaType(result.getResponse().getContentType())
                ))
                .andExpect(result -> assertTrue(
                        result.getResponse().getHeader("Cache-Control").contains("no-store")
                ));

        // An Admin decision is a state-changing request and must include a fresh CSRF token.
        CsrfSession adminCsrf = fetchCsrf(adminSession);
        String rejectionReason =
                "The ID-card image is unclear. Please upload a clearer image.";

        mockMvc.perform(
                        put(ADMIN_BASE_URL + "/" + firstVerificationRecordId + "/decision")
                                .session(adminCsrf.session())
                                .header(adminCsrf.headerName(), adminCsrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsBytes(
                                        new DecisionBody("REJECT", rejectionReason)
                                ))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$.decision").value("REJECT"));

        assertEquals(
                2,
                countAuditEvents(firstVerificationRecordId),
                "Viewing the image and rejecting it must each create an audit event."
        );

        // Student sees the rejection and is now eligible to resubmit.
        mockMvc.perform(
                        get(AFFILIATIONS_URL)
                                .session(studentSession)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].verificationStatus").value("REJECTED"))
                .andExpect(jsonPath("$[0].latestDecisionReason").value(rejectionReason))
                .andExpect(jsonPath("$[0].canResubmitVerification").value(true));

        // Second multipart submission creates a different VerificationRecord.
        CsrfSession resubmissionCsrf = fetchCsrf(studentSession);
        MvcResult secondUploadResult = mockMvc.perform(
                        multipart(uploadUrl(affiliation.affiliationId()))
                                .file(createValidPng())
                                .session(resubmissionCsrf.session())
                                .header(resubmissionCsrf.headerName(), resubmissionCsrf.token())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"))
                .andReturn();

        JsonNode secondUpload = objectMapper.readTree(
                secondUploadResult.getResponse().getContentAsString()
        );
        UUID secondVerificationRecordId = UUID.fromString(
                secondUpload.get("verificationRecordId").asText()
        );

        assertNotEquals(firstVerificationRecordId, secondVerificationRecordId);
        assertEquals(
                "REJECTED",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM verification_records WHERE id = ?",
                        String.class,
                        firstVerificationRecordId
                )
        );
        assertEquals(
                "PENDING",
                jdbcTemplate.queryForObject(
                        "SELECT status FROM verification_records WHERE id = ?",
                        String.class,
                        secondVerificationRecordId
                )
        );
        assertEquals(
                2,
                jdbcTemplate.queryForObject(
                        "SELECT verification_document_attempts FROM affiliations WHERE id = ?",
                        Integer.class,
                        affiliation.affiliationId()
                )
        );
        assertEquals(2, countDocumentsForAffiliation(affiliation.affiliationId()));
        assertEquals(2, countStoredFiles());

        // Admin queue must expose the new pending attempt, not the old rejected one.
        mockMvc.perform(
                        get(ADMIN_BASE_URL)
                                .session(adminSession)
                                .param("page", "0")
                                .param("size", "20")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].verificationRecordId")
                        .value(hasItem(secondVerificationRecordId.toString())));

        // Admin can retrieve the new attempt's private image as well.
        mockMvc.perform(
                        get(ADMIN_BASE_URL + "/" + secondVerificationRecordId + "/document")
                                .session(adminSession)
                )
                .andExpect(status().isOk());

        assertEquals(1, countAuditEvents(secondVerificationRecordId));
    }

    private TestAccount createAccount(boolean admin) {
        TestAccount account = transactionTemplate.execute(status -> {
            String uniqueId = UUID.randomUUID().toString().replace("-", "");
            String username = "http" + uniqueId.substring(0, 16);
            String email = testEmailPrefix + "-" + uniqueId
                    + "@integration.researchconnect.test";

            User user = new User();
            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEmailVerifiedAt(Instant.now());
            entityManager.persist(user);
            entityManager.flush();

            assignRole(user, "STUDENT");
            if (admin) {
                assignRole(user, "ADMIN");
            }
            entityManager.flush();

            return new TestAccount(user.getId(), username);
        });

        assertNotNull(account);
        return account;
    }

    private void assignRole(User user, String roleCode) {
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role, "Required role must be seeded: " + roleCode);

        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), role.getCode()));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
    }

    private AffiliationFixture createPendingAffiliation(TestAccount owner) {
        AffiliationFixture fixture = transactionTemplate.execute(status -> {
            User user = entityManager.find(User.class, owner.userId());
            assertNotNull(user);

            Affiliation affiliation = new Affiliation();
            affiliation.setUser(user);
            affiliation.setInstitutionCode("DIU");
            affiliation.setInstitutionName("Daffodil International University");
            affiliation.setDepartmentName("Computer Science and Engineering");
            affiliation.setProgramName("BSc in CSE");
            affiliation.setAffiliationType(AffiliationType.STUDENT);
            affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
            affiliation.setCurrent(true);
            affiliation.setSubmittedAt(Instant.now());
            affiliation.setVerificationDocumentAttempts(0);
            entityManager.persist(affiliation);
            entityManager.flush();

            VerificationRecord verificationRecord = new VerificationRecord();
            verificationRecord.setUser(user);
            verificationRecord.setAffiliation(affiliation);
            verificationRecord.setClaimType(VerificationClaimType.STUDENT_AFFILIATION);
            verificationRecord.setVerificationMethod(EMAIL_OWNERSHIP_OTP);
            verificationRecord.setStatus(VerificationStatus.PENDING);
            entityManager.persist(verificationRecord);
            entityManager.flush();

            return new AffiliationFixture(
                    user.getId(),
                    affiliation.getId(),
                    verificationRecord.getId()
            );
        });

        assertNotNull(fixture);
        return fixture;
    }

    private MockHttpSession login(TestAccount account) throws Exception {
        CsrfSession initialCsrf = fetchCsrf(null);

        String loginBody = objectMapper.writeValueAsString(
                new LoginBody(account.username(), TEST_PASSWORD)
        );

        MvcResult result = mockMvc.perform(
                        post(LOGIN_URL)
                                .session(initialCsrf.session())
                                .header(initialCsrf.headerName(), initialCsrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody)
                )
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(authenticatedSession);
        return authenticatedSession;
    }

    private CsrfSession fetchCsrf(MockHttpSession existingSession) throws Exception {
        var request = get(CSRF_URL);
        if (existingSession != null) {
            request.session(existingSession);
        }

        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session, "CSRF endpoint must establish an HTTP session.");

        JsonNode response = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = response.path("token").asText();
        String headerName = response.path("headerName").asText();
        assertFalse(token.isBlank());
        assertFalse(headerName.isBlank());

        return new CsrfSession(session, token, headerName);
    }

    private MockMultipartFile createValidPng() {
        BufferedImage image = new BufferedImage(
                320,
                200,
                BufferedImage.TYPE_INT_RGB
        );
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            if (!ImageIO.write(image, "png", output)) {
                throw new IllegalStateException("Unable to generate test PNG image.");
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate test PNG image.", exception);
        }

        return new MockMultipartFile(
                "file",
                "synthetic-test-id.png",
                "image/png",
                output.toByteArray()
        );
    }

    private String uploadUrl(UUID affiliationId) {
        return AFFILIATIONS_URL + "/" + affiliationId + "/verification-document";
    }

    private int countDocuments(UUID verificationRecordId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM verification_documents WHERE verification_record_id = ?",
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
                JOIN verification_records vr ON vr.id = vd.verification_record_id
                WHERE vr.affiliation_id = ?
                """,
                Integer.class,
                affiliationId
        );
        return count == null ? 0 : count;
    }

    private boolean documentExists(UUID documentId) {
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM verification_documents WHERE id = ?)",
                Boolean.class,
                documentId
        );
        return Boolean.TRUE.equals(exists);
    }

    private int countAuditEvents(UUID verificationRecordId) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM affiliation_verification_audit_events WHERE verification_record_id = ?",
                Integer.class,
                verificationRecordId
        );
        return count == null ? 0 : count;
    }

    private int countStoredFiles() {
        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(TEST_STORAGE_DIRECTORY)) {
            return (int) files.count();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to inspect test storage.", exception);
        }
    }

    private void deleteUploadRateLimitBuckets(List<UUID> userIds) {
        for (UUID userId : userIds) {
            for (RateLimitBucketType bucketType : List.of(
                    RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_HOURLY,
                    RateLimitBucketType.AFFIL_DOC_UPLOAD_USER_DAILY
            )) {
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
                    java.util.Arrays.fill(digest, (byte) 0);
                }
            }
        }
    }

    private void clearTestStorage() {
        if (!Files.exists(TEST_STORAGE_DIRECTORY)) {
            return;
        }
        try (Stream<Path> files = Files.list(TEST_STORAGE_DIRECTORY)) {
            for (Path file : files.toList()) {
                Files.deleteIfExists(file);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to clear test storage.", exception);
        }
    }

    private record TestAccount(UUID userId, String username) { }
    private record AffiliationFixture(
            UUID userId,
            UUID affiliationId,
            UUID initialVerificationRecordId
    ) { }
    private record CsrfSession(MockHttpSession session, String token, String headerName) { }
    private record LoginBody(String username, String password) { }
    private record DecisionBody(String decision, String reason) { }
}
