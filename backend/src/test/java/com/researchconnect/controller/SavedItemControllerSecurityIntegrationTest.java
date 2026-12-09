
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

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SavedItemControllerSecurityIntegrationTest {

    private static final String LOGIN_URL = "/api/v1/auth/login";
    private static final String CSRF_URL = "/api/v1/auth/csrf";
    private static final String SAVED_ITEMS_URL = "/api/v1/saved-items";

    private static final String TEST_PASSWORD =
            "ResearchConnect-Saved-Items-Test-Password-2026!";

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
    private String emailPrefix;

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
                "Saved-item security tests must never use the development database."
        );

        emailPrefix = "saved-item-security-"
                + UUID.randomUUID().toString().replace("-", "");
    }

    @AfterEach
    void cleanUp() {
        if (emailPrefix == null) {
            return;
        }

        jdbcTemplate.update(
                "DELETE FROM users WHERE email LIKE ?",
                emailPrefix + "-%@integration.researchconnect.test"
        );
    }

    @Test
    void activeStudentCanReadAnEmptySavedItemsList() throws Exception {
        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        get(SAVED_ITEMS_URL)
                                .session(session)
                                .param("page", "0")
                                .param("size", "20")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void activeFacultyCanReadAnEmptySavedItemsList() throws Exception {
        TestAccount faculty = createAccount("FACULTY");
        MockHttpSession session = login(faculty);

        mockMvc.perform(
                        get(SAVED_ITEMS_URL)
                                .session(session)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void administratorWithoutResearcherRoleCannotAccessSavedItems()
            throws Exception {
        TestAccount admin = createAccount("ADMIN");
        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get(SAVED_ITEMS_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void mixedRoleAdministratorIsRejectedBySavedItemService()
            throws Exception {
        TestAccount mixedRoleAccount = createAccount("STUDENT");
        grantAdditionalRole(mixedRoleAccount, "ADMIN");

        MockHttpSession session = login(mixedRoleAccount);

        mockMvc.perform(
                        get(SAVED_ITEMS_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void saveRequestRequiresCsrfToken() throws Exception {
        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        String requestBody = """
                {
                    "itemType": "RESEARCHER",
                    "itemId": "%s"
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(
                        post(SAVED_ITEMS_URL)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void validCsrfTokenAllowsStudentRequestToReachServiceLayer()
            throws Exception {
        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        CsrfSession csrf = fetchCsrf(session);

        UUID unknownResearcherId = UUID.randomUUID();

        String requestBody = """
                {
                    "itemType": "RESEARCHER",
                    "itemId": "%s"
                }
                """.formatted(unknownResearcherId);

        /*
         * The unknown researcher should produce 404 from the service.
         * Receiving 404 instead of 403 confirms that authentication,
         * role authorization and CSRF validation all passed.
         */
        mockMvc.perform(
                        post(SAVED_ITEMS_URL)
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isNotFound());
    }

    private TestAccount createAccount(String roleCode) {
        TestAccount account = transactionTemplate.execute(transaction -> {
            String username = "sasi"
                    + UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 12);

            String email = emailPrefix + "-" + username
                    + "@integration.researchconnect.test";

            User user = new User();
            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash(passwordEncoder.encode(TEST_PASSWORD));
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setEmailVerifiedAt(Instant.now());

            entityManager.persist(user);
            entityManager.flush();

            Role role = entityManager.find(Role.class, roleCode);
            if (role == null) {
                throw new IllegalStateException(
                        "Required role does not exist: " + roleCode
                );
            }

            UserRole userRole = new UserRole();
            userRole.setId(new UserRoleId(user.getId(), roleCode));
            userRole.setUser(user);
            userRole.setRole(role);

            entityManager.persist(userRole);
            entityManager.flush();

            return new TestAccount(user.getId(), username);
        });

        return Objects.requireNonNull(account);
    }

    private void grantAdditionalRole(
            TestAccount account,
            String roleCode
    ) {
        transactionTemplate.executeWithoutResult(transaction -> {
            User user = entityManager.find(User.class, account.userId());
            Role role = entityManager.find(Role.class, roleCode);

            if (user == null || role == null) {
                throw new IllegalStateException(
                        "User or role was not found while adding a test role."
                );
            }

            UserRole userRole = new UserRole();
            userRole.setId(new UserRoleId(user.getId(), roleCode));
            userRole.setUser(user);
            userRole.setRole(role);

            entityManager.persist(userRole);
            entityManager.flush();
        });
    }

    private MockHttpSession login(TestAccount account) throws Exception {
        CsrfSession initialCsrf = fetchCsrf(null);

        String loginBody = """
                {
                    "username": "%s",
                    "password": "%s"
                }
                """.formatted(account.username(), TEST_PASSWORD);

        MvcResult loginResult = mockMvc.perform(
                        post(LOGIN_URL)
                                .session(initialCsrf.session())
                                .header(initialCsrf.headerName(), initialCsrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(loginBody)
                )
                .andExpect(status().isOk())
                .andReturn();

        MockHttpSession authenticatedSession =
                (MockHttpSession) loginResult.getRequest().getSession(false);

        assertNotNull(authenticatedSession);
        return authenticatedSession;
    }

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
                (MockHttpSession) result.getRequest().getSession(false);

        assertNotNull(session);

        String json = result.getResponse().getContentAsString();
        String token = extractJsonField(json, "token");
        String headerName = extractJsonField(json, "headerName");

        assertFalse(token.isBlank());
        assertFalse(headerName.isBlank());

        return new CsrfSession(session, token, headerName);
    }

    private String extractJsonField(String json, String fieldName) {
        Pattern pattern = Pattern.compile(
                "\\\"" + Pattern.quote(fieldName)
                        + "\\\"\\s*:\\s*\\\"([^\\\"]+)\\\""
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "JSON field was not found: " + fieldName
            );
        }

        return matcher.group(1);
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
