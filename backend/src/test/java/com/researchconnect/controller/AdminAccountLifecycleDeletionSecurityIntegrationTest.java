package com.researchconnect.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccountLifecycleDeletionSecurityIntegrationTest {

    private static final String TEST_PASSWORD =
            "ResearchGate-Deletion-Test-Password-2026!";

    private static final String VALID_REASON =
            "Approved permanent account removal request";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private String emailPrefix;
    private String usernamePrefix;

    private final List<UUID> createdUserIds = new ArrayList<>();

    @BeforeEach
    void setUp() {

        transactionTemplate = new TransactionTemplate(transactionManager);

        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Deletion HTTP tests must never use the development database."
        );

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 10);

        emailPrefix = "account-deletion-http-it-" + suffix + "-";
        usernamePrefix = "adhi" + suffix;
    }

    @AfterEach
    void cleanUp() {

        for (UUID userId : createdUserIds) {
            jdbcTemplate.update(
                    "DELETE FROM account_lifecycle_audit_events WHERE actor_user_id = ? OR target_user_id = ?",
                    userId,
                    userId
            );
        }

        for (UUID userId : createdUserIds) {
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
        }

        createdUserIds.clear();
    }

    @Test
    void unauthenticatedRequestCannotPseudonymizeAccount() throws Exception {

        TestAccount target = createAccount(false);

        mockMvc.perform(
                        delete(deletionUrl(target.userId()))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validBody())
                )
                .andExpect(status().is4xxClientError());

        assertEquals("ACTIVE", accountStatus(target.userId()));
        assertEquals(0L, auditCount(target.userId()));
    }

    @Test
    void ordinaryStudentCannotPseudonymizeAnotherAccount() throws Exception {

        TestAccount student = createAccount(false);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(student);
        CsrfSession csrfSession = fetchCsrf(session);

        mockMvc.perform(
                        delete(deletionUrl(target.userId()))
                                .session(csrfSession.session())
                                .header(csrfSession.headerName(), csrfSession.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validBody())
                )
                .andExpect(status().isForbidden());

        assertEquals("ACTIVE", accountStatus(target.userId()));
        assertEquals(0L, auditCount(target.userId()));
    }

    @Test
    void adminCanPseudonymizeAccountAndReadItsAuditHistory() throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        // Preserve the pre-deletion session to verify credential-version invalidation.
        MockHttpSession targetSession = login(target);

        MockHttpSession adminSession = login(admin);
        CsrfSession csrfSession = fetchCsrf(adminSession);

        mockMvc.perform(
                        delete(deletionUrl(target.userId()))
                                .session(csrfSession.session())
                                .header(csrfSession.headerName(), csrfSession.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validBody())
                )
                .andExpect(status().isNoContent());

        assertEquals("DELETED", accountStatus(target.userId()));
        assertEquals(1L, credentialVersion(target.userId()));
        assertEquals(1L, auditCount(target.userId()));

        mockMvc.perform(
                        get("/api/v1/admin/users/{userId}", target.userId())
                                .session(csrfSession.session())
                )
                .andExpect(status().isNotFound());

        MvcResult directoryResult = mockMvc.perform(
                        get("/api/v1/admin/users")
                                .param("accountType", "STUDENT")
                                .param("page", "0")
                                .param("size", "100")
                                .session(csrfSession.session())
                )
                .andExpect(status().isOk())
                .andReturn();

        String directoryJson = directoryResult.getResponse().getContentAsString();
        assertFalse(directoryJson.contains(target.userId().toString()));
        assertFalse(directoryJson.contains(target.username()));

        mockMvc.perform(
                        get("/api/v1/profiles/me")
                                .session(targetSession)
                )
                .andExpect(status().isUnauthorized());

        MvcResult historyResult = mockMvc.perform(
                        get("/api/v1/admin/users/{userId}/lifecycle-audit-events", target.userId())
                                .session(csrfSession.session())
                )
                .andExpect(status().isOk())
                .andReturn();

        String historyJson = historyResult.getResponse().getContentAsString();
        assertTrue(historyJson.contains("ACCOUNT_PSEUDONYMIZED"));
        assertTrue(historyJson.contains(admin.username()));
    }

    @Test
    void deletionRequiresCsrfToken() throws Exception {

        TestAccount admin = createAccount(true);
        TestAccount target = createAccount(false);

        MockHttpSession session = login(admin);

        mockMvc.perform(
                        delete(deletionUrl(target.userId()))
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validBody())
                )
                .andExpect(status().isForbidden());

        assertEquals("ACTIVE", accountStatus(target.userId()));
        assertEquals(0L, auditCount(target.userId()));
    }

    private TestAccount createAccount(boolean admin) {

        TestAccount account = transactionTemplate.execute(status -> {

            String unique = UUID.randomUUID()
                    .toString()
                    .replace("-", "");

            String username = usernamePrefix + unique.substring(0, 12);
            String email = emailPrefix + unique
                    + "@integration.researchgate.test";

            UUID userId = UUID.randomUUID();

            jdbcTemplate.update(
                    """
                    INSERT INTO users (
                        id, username, email, password_hash, account_status,
                        email_verified_at, credential_version, version,
                        created_at, updated_at
                    )
                    VALUES (?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP,
                            0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                    """,
                    userId,
                    username,
                    email,
                    passwordEncoder.encode(TEST_PASSWORD)
            );

            jdbcTemplate.update(
                    "INSERT INTO user_roles (user_id, role_code, granted_at) VALUES (?, 'STUDENT', CURRENT_TIMESTAMP)",
                    userId
            );

            if (admin) {
                jdbcTemplate.update(
                        "INSERT INTO user_roles (user_id, role_code, granted_at) VALUES (?, 'ADMIN', CURRENT_TIMESTAMP)",
                        userId
                );
            }

            return new TestAccount(userId, username);
        });

        Objects.requireNonNull(account);
        createdUserIds.add(account.userId());
        return account;
    }

    private MockHttpSession login(TestAccount account) throws Exception {

        CsrfSession initialCsrf = fetchCsrf(null);

        String loginBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(account.username(), TEST_PASSWORD);

        MvcResult result = mockMvc.perform(
                        post("/api/v1/auth/login")
                                .session(initialCsrf.session())
                                .header(initialCsrf.headerName(), initialCsrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody)
                )
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) result.getRequest().getSession(false);

        assertNotNull(session);
        return session;
    }

    private CsrfSession fetchCsrf(MockHttpSession existingSession) throws Exception {

        var builder = get("/api/v1/auth/csrf");
        if (existingSession != null) {
            builder.session(existingSession);
        }

        MvcResult result = mockMvc.perform(builder)
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);

        String json = result.getResponse().getContentAsString();
        return new CsrfSession(
                session,
                extract(json, "token"),
                extract(json, "headerName")
        );
    }

    private String extract(String json, String field) {
        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(field) + "\"\\s*:\\s*\"([^\"]+)\""
        );
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            throw new IllegalStateException("Missing JSON field: " + field);
        }
        return matcher.group(1);
    }

    private String deletionUrl(UUID userId) {
        return "/api/v1/admin/users/" + userId;
    }

    private String validBody() {
        return """
                {
                    "confirmation": "DELETE",
                    "reason": "%s"
                }
                """.formatted(VALID_REASON);
    }

    private String accountStatus(UUID userId) {
        return jdbcTemplate.queryForObject(
                "SELECT account_status FROM users WHERE id = ?",
                String.class,
                userId
        );
    }

    private long credentialVersion(UUID userId) {
        Long value = jdbcTemplate.queryForObject(
                "SELECT credential_version FROM users WHERE id = ?",
                Long.class,
                userId
        );
        return Objects.requireNonNull(value);
    }

    private long auditCount(UUID targetUserId) {
        Long value = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account_lifecycle_audit_events WHERE target_user_id = ?",
                Long.class,
                targetUserId
        );
        return Objects.requireNonNull(value);
    }

    private record TestAccount(UUID userId, String username) {
    }

    private record CsrfSession(
            MockHttpSession session,
            String token,
            String headerName
    ) {
    }
}
