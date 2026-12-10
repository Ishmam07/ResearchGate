package com.researchconnect.controller;

import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAffiliationVerificationSecurityIntegrationTest {

    private static final String ADMIN_QUEUE_URL =
            "/api/v1/admin/affiliation-verifications";

    private static final String COLLABORATION_AUDIT_URL =
            "/api/v1/admin/collaboration-request-audit-events";

    private static final String LOGIN_URL =
            "/api/v1/auth/login";

    private static final String CSRF_URL =
            "/api/v1/auth/csrf";

    private static final String TEST_PASSWORD =
            "ResearchConnect-Test-Password-2026!";

    /*
     * Isolated private storage directory.
     * HTTP security tests must not touch real uploaded documents.
     */

    private static final Path TEST_STORAGE_DIRECTORY =
            Path.of(
                    System.getProperty("java.io.tmpdir"),
                    "researchconnect-admin-security-it-" + UUID.randomUUID()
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PersistenceContext
    private EntityManager entityManager;

    private TransactionTemplate transactionTemplate;

    private String testEmailPrefix;

    // ==========================================
    // SETUP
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
                "HTTP security tests must never use the development database."
        );

        testEmailPrefix =
                "admin-security-it-" + UUID.randomUUID();

        createTestStorageDirectory();
    }

    // ==========================================
    // CLEANUP
    // ==========================================

    @AfterEach
    void cleanUp() {

        if (testEmailPrefix == null) {
            return;
        }

        String emailPattern =
                testEmailPrefix
                        + "-%@integration.researchconnect.test";

        /*
         * user_roles are deleted through ON DELETE CASCADE.
         */

        jdbcTemplate.update(
                "DELETE FROM users WHERE email LIKE ?",
                emailPattern
        );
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
                    "Unable to remove HTTP security test storage.",
                    exception
            );
        }
    }

    // ==========================================
    // TEST 1: UNAUTHENTICATED USER IS DENIED
    // ==========================================

    @Test
    void unauthenticatedUserCannotAccessAdminQueue()
            throws Exception {

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL)
                )
                .andExpect(status().is4xxClientError());
    }

    // ==========================================
    // TEST 2: ORDINARY USER IS DENIED
    // ==========================================

    @Test
    void ordinaryAuthenticatedUserCannotAccessAdminQueue()
            throws Exception {

        TestAccount account = createAccount(false);

        MockHttpSession session = login(account);

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        get(COLLABORATION_AUDIT_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // TEST 3: ORDINARY USER CANNOT ACCESS AUDIT HISTORY
    // ==========================================

    @Test
    void ordinaryAuthenticatedUserCannotAccessAdminAuditHistory()
            throws Exception {

        TestAccount account = createAccount(false);
        MockHttpSession session = login(account);
        UUID verificationRecordId = UUID.randomUUID();

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL + "/" + verificationRecordId + "/audit-events")
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // TEST 4: ACTIVE ADMIN CAN ACCESS QUEUE
    // ==========================================

    @Test
    void activeAdminCanAccessAdminQueue()
            throws Exception {

        TestAccount account = createAccount(true);

        MockHttpSession session = login(account);

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL)
                                .session(session)
                                .param("page", "0")
                                .param("size", "20")
                )
                .andExpect(status().isOk());
    }

    // ==========================================
    // TEST 5: ACTIVE ADMIN CAN REACH AUDIT HISTORY SERVICE
    // ==========================================

    @Test
    void activeAdminCanReachAuditHistoryEndpoint()
            throws Exception {

        TestAccount account = createAccount(true);
        MockHttpSession session = login(account);
        UUID unknownVerificationRecordId = UUID.randomUUID();

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL + "/" + unknownVerificationRecordId + "/audit-events")
                                .session(session)
                )
                .andExpect(status().isNotFound());
    }

    // ==========================================
    // TEST 6: COLLABORATION AUDIT IS ADMIN-ONLY
    // ==========================================

    @Test
    void unauthenticatedUserCannotAccessCollaborationRequestAudit() throws Exception {
        mockMvc.perform(get(COLLABORATION_AUDIT_URL))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void ordinaryStudentCannotAccessCollaborationRequestAudit() throws Exception {
        TestAccount account = createAccount(false);
        MockHttpSession session = login(account);

        mockMvc.perform(get(COLLABORATION_AUDIT_URL).session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void activeAdminCanSearchCollaborationRequestAudit() throws Exception {
        TestAccount account = createAccount(true);
        MockHttpSession session = login(account);

        mockMvc.perform(
                        get(COLLABORATION_AUDIT_URL)
                                .session(session)
                                .param("requestType", "RESEARCH_PROJECT_INVITATION")
                                .param("page", "0")
                                .param("size", "20")
                )
                .andExpect(status().isOk());
    }

    // ==========================================
    // TEST 7: ROLE REVOCATION INVALIDATES OLD SESSION
    // ==========================================

    @Test
    void revokedAdminRoleCannotUseExistingAuthenticatedSession()
            throws Exception {

        TestAccount account = createAccount(true);

        MockHttpSession session = login(account);

        /*
         * The session still contains ROLE_ADMIN.
         * Remove the role directly from the database.
         */

        transactionTemplate.executeWithoutResult(status ->
                jdbcTemplate.update(
                        """
                        DELETE FROM user_roles
                        WHERE user_id = ?
                          AND role_code = 'ADMIN'
                        """,
                        account.userId()
                )
        );

        /*
         * SecurityFilterChain still sees the previously loaded role.
         *
         * AdminAuthorizationServiceImpl re-checks the database
         * and must reject this stale Admin session.
         */

        mockMvc.perform(
                        get(ADMIN_QUEUE_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    // ==========================================
    // TEST 7: ADMIN OPERATIONS REQUIRE CSRF
    // ==========================================

    @Test
    void adminDecisionRequiresValidCsrfToken()
            throws Exception {

        TestAccount account = createAccount(true);

        MockHttpSession session = login(account);

        UUID unknownVerificationRecordId = UUID.randomUUID();

        String decisionUrl =
                ADMIN_QUEUE_URL
                        + "/" + unknownVerificationRecordId
                        + "/decision";

        String requestBody = """
                {
                    "decision": "APPROVE",
                    "reason": "The university ID card details were reviewed."
                }
                """;

        /*
         * Request without CSRF token must be rejected
         * before reaching the decision service.
         */

        mockMvc.perform(
                        put(decisionUrl)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isForbidden());

        /*
         * Login clears the previous CSRF token.
         * Fetch a fresh token from the application's CSRF endpoint.
         */

        CsrfSession csrfSession = fetchCsrf(session);

        /*
         * With a valid CSRF token, the request passes the
         * CSRF filter and reaches the service.
         *
         * The UUID intentionally does not exist, so the service
         * should return 404 instead of 403.
         */

        mockMvc.perform(
                        put(decisionUrl)
                                .session(csrfSession.session())
                                .header(
                                        csrfSession.headerName(),
                                        csrfSession.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isNotFound());
    }

    // ==========================================
    // REAL LOGIN FLOW
    // ==========================================

    private MockHttpSession login(TestAccount account)
            throws Exception {

        /*
         * 1. Obtain an initial CSRF token.
         */

        CsrfSession initialCsrf = fetchCsrf(null);

        /*
         * 2. Authenticate using the real login endpoint.
         *
         * LoginService loads database roles and creates
         * the authenticated session.
         */

        String loginBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(
                account.username(),
                TEST_PASSWORD
        );

        MvcResult loginResult = mockMvc.perform(
                        post(LOGIN_URL)
                                .session(initialCsrf.session())
                                .header(
                                        initialCsrf.headerName(),
                                        initialCsrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody)
                )
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) loginResult
                        .getRequest()
                        .getSession(false);

        assertNotNull(
                authenticatedSession,
                "Successful login must establish an HTTP session."
        );

        return authenticatedSession;
    }

    // ==========================================
    // FETCH CSRF TOKEN
    // ==========================================

    private CsrfSession fetchCsrf(MockHttpSession existingSession)
            throws Exception {

        var requestBuilder = get(CSRF_URL);

        if (existingSession != null) {
            requestBuilder.session(existingSession);
        }

        MvcResult result = mockMvc.perform(requestBuilder)
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) result
                        .getRequest()
                        .getSession(false);

        assertNotNull(
                session,
                "CSRF endpoint must establish an HTTP session."
        );

        String json = result.getResponse().getContentAsString();

        String token = extractJsonField(json, "token");

        String headerName =
                extractJsonField(json, "headerName");

        assertFalse(token.isBlank());
        assertFalse(headerName.isBlank());

        return new CsrfSession(
                session,
                token,
                headerName
        );
    }

    // ==========================================
    // CREATE TEST ACCOUNT
    // ==========================================

    private TestAccount createAccount(boolean admin) {

        TestAccount account = transactionTemplate.execute(status -> {

            String uniqueId = UUID.randomUUID()
                    .toString()
                    .replace("-", "");

            String username =
                    "sec" + uniqueId.substring(0, 18);

            String email =
                    testEmailPrefix
                            + "-" + uniqueId
                            + "@integration.researchconnect.test";

            User user = new User();

            user.setUsername(username);
            user.setEmail(email);

            user.setPasswordHash(
                    passwordEncoder.encode(TEST_PASSWORD)
            );

            user.setAccountStatus(
                    com.researchconnect.enums.AccountStatus.ACTIVE
            );

            user.setEmailVerifiedAt(
                    java.time.Instant.now()
            );

            entityManager.persist(user);
            entityManager.flush();

            // Every test account receives its regular STUDENT role.

            assignRole(user, "STUDENT");

            if (admin) {
                assignRole(user, "ADMIN");
            }

            entityManager.flush();

            return new TestAccount(
                    user.getId(),
                    username
            );
        });

        return Objects.requireNonNull(account);
    }

    // ==========================================
    // ASSIGN DATABASE ROLE
    // ==========================================

    private void assignRole(
            User user,
            String roleCode
    ) {

        Role role = entityManager.find(
                Role.class,
                roleCode
        );

        assertNotNull(
                role,
                "Role must exist in the database: " + roleCode
        );

        UserRole userRole = new UserRole();

        userRole.setId(
                new UserRoleId(
                        user.getId(),
                        role.getCode()
                )
        );

        userRole.setUser(user);
        userRole.setRole(role);

        entityManager.persist(userRole);
    }

    // ==========================================
    // EXTRACT A JSON STRING FIELD
    // ==========================================

    private String extractJsonField(
            String json,
            String fieldName
    ) {

        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(fieldName)
                        + "\"\\s*:\\s*\"([^\"]+)\""
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {

            throw new IllegalStateException(
                    "JSON field was not found: " + fieldName
            );
        }

        return matcher.group(1);
    }

    // ==========================================
    // TEMPORARY STORAGE
    // ==========================================

    private static void createTestStorageDirectory() {

        try {
            Files.createDirectories(TEST_STORAGE_DIRECTORY);

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to create HTTP security test storage.",
                    exception
            );
        }
    }

    // ==========================================
    // TEST DATA RECORDS
    // ==========================================

    private record TestAccount(
            UUID userId,
            String username
    ) {
    }

    private record CsrfSession(
            MockHttpSession session,
            String token,
            String headerName
    ) {
    }
}