package com.researchconnect.controller;

import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.enums.AccountStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccountLifecycleSecurityIntegrationTest {

    private static final String DEACTIVATION_URL =
            "/api/v1/admin/users/";

    private static final String LOGIN_URL =
            "/api/v1/auth/login";

    private static final String CSRF_URL =
            "/api/v1/auth/csrf";

    private static final String PROFILE_URL =
            "/api/v1/profiles/me";

    private static final String TEST_PASSWORD =
            "ResearchConnect-Test-Password-2026!";

    private static final String VALID_REASON =
            "Repeated violation of platform participation policy";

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

    private String usernamePrefix;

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
                "Account lifecycle HTTP tests must never use the development database."
        );

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "");

        testEmailPrefix =
                "account-lifecycle-security-it-" + suffix;

        // Keep generated usernames within the database's 32-character limit.
        usernamePrefix = "lci" + suffix.substring(0, 8);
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

        // Delete audit events before deleting their referenced users.
        jdbcTemplate.update(
                """
                DELETE FROM account_lifecycle_audit_events
                WHERE actor_user_id IN (
                    SELECT id FROM users WHERE email LIKE ?
                )
                OR target_user_id IN (
                    SELECT id FROM users WHERE email LIKE ?
                )
                """,
                emailPattern,
                emailPattern
        );

        // user_roles are deleted through ON DELETE CASCADE.
        jdbcTemplate.update(
                "DELETE FROM users WHERE email LIKE ?",
                emailPattern
        );
    }

    // ==========================================
    // TEST 1: UNAUTHENTICATED REQUEST
    // ==========================================

    @Test
    void unauthenticatedUserCannotDeactivateAccount()
            throws Exception {

        TestAccount target = createAccount(false);

        CsrfSession csrf = fetchCsrf(null);

        mockMvc.perform(
                        put(deactivationUrl(target.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().is4xxClientError());

        assertAccountRemainsActive(target.userId());

        assertEquals(
                0L,
                countAuditEvents(target.userId())
        );
    }

    // ==========================================
    // TEST 2: NON-ADMIN REQUEST
    // ==========================================

    @Test
    void ordinaryStudentCannotDeactivateAccount()
            throws Exception {

        TestAccount student = createAccount(false);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(student);
        CsrfSession csrf = fetchCsrf(session);

        mockMvc.perform(
                        put(deactivationUrl(target.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isForbidden());

        assertAccountRemainsActive(target.userId());

        assertEquals(
                0L,
                countAuditEvents(target.userId())
        );
    }

    // ==========================================
    // TEST 3: CSRF PROTECTION
    // ==========================================

    @Test
    void adminDeactivationRequiresValidCsrfToken()
            throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(admin);

        String url = deactivationUrl(target.userId());

        // Request without CSRF token must be rejected.

        mockMvc.perform(
                        put(url)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isForbidden());

        assertAccountRemainsActive(target.userId());

        assertEquals(
                0L,
                countAuditEvents(target.userId())
        );

        // Obtain a fresh CSRF token after authentication.

        CsrfSession csrf = fetchCsrf(session);

        mockMvc.perform(
                        put(url)
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isNoContent());

        assertAccountDeactivated(target.userId());

        assertEquals(
                1L,
                countAuditEvents(target.userId())
        );
    }

    // ==========================================
    // TEST 4: INVALIDATE EXISTING USER SESSION
    // ==========================================

    @Test
    void successfulDeactivationInvalidatesExistingTargetSession()
            throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        // Target logs in before being deactivated.

        MockHttpSession targetSession = login(target);

        MockHttpSession adminSession = login(admin);
        CsrfSession csrf = fetchCsrf(adminSession);

        mockMvc.perform(
                        put(deactivationUrl(target.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isNoContent());

        assertAccountDeactivated(target.userId());

        assertEquals(
                1L,
                countAuditEvents(target.userId())
        );

        // The previous credential version must no longer be accepted.

        mockMvc.perform(
                        get(PROFILE_URL)
                                .session(targetSession)
                )
                .andExpect(status().isUnauthorized());
    }

    // ==========================================
    // TEST 5: MIXED-ROLE ADMIN TARGET
    // ==========================================

    @Test
    void mixedRoleAdminAccountCannotBeDeactivated()
            throws Exception {

        TestAccount admin = createAccount(true);

        // This target has both STUDENT and ADMIN roles.
        TestAccount mixedRoleTarget = createAccount(true);

        MockHttpSession adminSession = login(admin);
        CsrfSession csrf = fetchCsrf(adminSession);

        mockMvc.perform(
                        put(deactivationUrl(mixedRoleTarget.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isNotFound());

        assertAccountRemainsActive(mixedRoleTarget.userId());

        assertEquals(
                0L,
                countAuditEvents(mixedRoleTarget.userId())
        );
    }

    // ==========================================
    // TEST 6: INVALID REQUEST BODY
    // ==========================================

    @Test
    void invalidDeactivationRequestIsRejected()
            throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(admin);
        CsrfSession csrf = fetchCsrf(session);

        String invalidBody = """
                {
                    "confirmation": "DEACTIVATE",
                    "reason": "Short"
                }
                """;

        mockMvc.perform(
                        put(deactivationUrl(target.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidBody)
                )
                .andExpect(status().isBadRequest());

        assertAccountRemainsActive(target.userId());

        assertEquals(
                0L,
                countAuditEvents(target.userId())
        );
    }

    // ==========================================
    // TEST 7: INACTIVE ADMIN CANNOT OPERATE
    // ==========================================

    @Test
    void inactiveAdministratorCannotUsePreviouslyAuthenticatedSession()
            throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(admin);
        CsrfSession csrf = fetchCsrf(session);

        /*
         * Deactivate the Admin directly without incrementing
         * credential_version.
         *
         * This ensures the request reaches database-backed
         * Admin authorization rather than failing only because
         * of session credential-version mismatch.
         */

        jdbcTemplate.update(
                """
                UPDATE users
                SET account_status = 'DEACTIVATED'
                WHERE id = ?
                """,
                admin.userId()
        );

        mockMvc.perform(
                        put(deactivationUrl(target.userId()))
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequestBody())
                )
                .andExpect(status().isForbidden());

        assertAccountRemainsActive(target.userId());

        assertEquals(
                0L,
                countAuditEvents(target.userId())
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
                    usernamePrefix + uniqueId.substring(0, 12);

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

            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEmailVerifiedAt(Instant.now());

            entityManager.persist(user);
            entityManager.flush();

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
                "Required role must exist in database: " + roleCode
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
    // REAL LOGIN FLOW
    // ==========================================

    private MockHttpSession login(TestAccount account)
            throws Exception {

        CsrfSession initialCsrf = fetchCsrf(null);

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

    private CsrfSession fetchCsrf(
            MockHttpSession existingSession
    ) throws Exception {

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

        String headerName = extractJsonField(json, "headerName");

        assertFalse(token.isBlank());
        assertFalse(headerName.isBlank());

        return new CsrfSession(session, token, headerName);
    }

    // ==========================================
    // EXTRACT JSON STRING FIELD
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
    // DATABASE ASSERTIONS
    // ==========================================

    private void assertAccountRemainsActive(UUID userId) {

        String accountStatus = jdbcTemplate.queryForObject(
                "SELECT account_status FROM users WHERE id = ?",
                String.class,
                userId
        );

        assertEquals("ACTIVE", accountStatus);
        assertEquals(0L, getCredentialVersion(userId));
    }

    private void assertAccountDeactivated(UUID userId) {

        String accountStatus = jdbcTemplate.queryForObject(
                "SELECT account_status FROM users WHERE id = ?",
                String.class,
                userId
        );

        assertEquals("DEACTIVATED", accountStatus);
        assertEquals(1L, getCredentialVersion(userId));

        Object deletedAt = jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM users WHERE id = ?",
                Object.class,
                userId
        );

        assertNull(deletedAt);
    }

    private long getCredentialVersion(UUID userId) {

        Long value = jdbcTemplate.queryForObject(
                "SELECT credential_version FROM users WHERE id = ?",
                Long.class,
                userId
        );

        return Objects.requireNonNull(
                value,
                "Credential version must not be null."
        );
    }

    private long countAuditEvents(UUID targetUserId) {

        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM account_lifecycle_audit_events
                WHERE target_user_id = ?
                """,
                Long.class,
                targetUserId
        );

        return Objects.requireNonNull(
                count,
                "Audit event count must not be null."
        );
    }

    // ==========================================
    // REQUEST HELPERS
    // ==========================================

    private String deactivationUrl(UUID targetUserId) {

        return DEACTIVATION_URL
                + targetUserId
                + "/deactivation";
    }

    private String validRequestBody() {

        return """
                {
                    "confirmation": "DEACTIVATE",
                    "reason": "%s"
                }
                """.formatted(VALID_REASON);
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