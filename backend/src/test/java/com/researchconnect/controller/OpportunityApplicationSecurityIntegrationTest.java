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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpportunityApplicationSecurityIntegrationTest {

    private static final String LOGIN_URL = "/api/v1/auth/login";
    private static final String CSRF_URL = "/api/v1/auth/csrf";
    private static final String TEST_PASSWORD =
            "ResearchConnect-Application-Test-Password-2026!";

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
                "Opportunity application HTTP tests must never use the development database."
        );

        emailPrefix = "opportunity-application-security-"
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
    void administratorWithoutResearcherRoleCannotReadApplicantApplicationArea()
            throws Exception {

        TestAccount admin = createAccount("ADMIN");
        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get("/api/v1/opportunity-applications/me")
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorWithoutResearcherRoleCannotReadReceivedApplicationInbox()
            throws Exception {

        TestAccount admin = createAccount("ADMIN");
        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get("/api/v1/opportunity-applications/received/me")
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void activeStudentCanReadAnEmptyReceivedApplicationInbox()
            throws Exception {

        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        get("/api/v1/opportunity-applications/received/me")
                                .session(session)
                )
                .andExpect(status().isOk());
    }

    @Test
    void mixedRoleAdministratorIsRejectedByApplicationService()
            throws Exception {

        TestAccount mixedRoleAccount = createAccount("STUDENT");
        grantAdditionalRole(mixedRoleAccount, "ADMIN");
        MockHttpSession session = login(mixedRoleAccount);

        mockMvc.perform(
                        get("/api/v1/opportunity-applications/me")
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }


    @Test
    void studentApplicationSubmissionRequiresCsrfToken()
            throws Exception {

        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        post("/api/v1/opportunities/{opportunityId}/applications",
                                UUID.randomUUID())
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isForbidden());
    }


    @Test
    void administratorWithoutResearcherRoleCannotReadInvitationInbox()
            throws Exception {

        TestAccount admin = createAccount("ADMIN");
        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get("/api/v1/opportunity-invitations/me")
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void studentInvitationSubmissionRequiresCsrfToken()
            throws Exception {

        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        post("/api/v1/opportunities/{opportunityId}/invitations",
                                UUID.randomUUID())
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorWithoutResearcherRoleCannotReadProjectInvitationInbox()
            throws Exception {

        TestAccount admin = createAccount("ADMIN");
        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get("/api/v1/project-invitations/me")
                                .session(session)
                )
                .andExpect(status().isForbidden());
        mockMvc.perform(
                        get("/api/v1/project-invitations/sent")
                                .session(session)
                )
                .andExpect(status().isForbidden());

        UUID projectId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/responsibilities", projectId)
                        .session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/tasks", projectId)
                        .session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/contributions", projectId)
                        .session(session))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/working-agreements/versions", projectId)
                        .session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void activeStudentCanReadEmptyProjectInvitationInboxAndSharedProjectList()
            throws Exception {

        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        get("/api/v1/project-invitations/me")
                                .session(session)
                )
                .andExpect(status().isOk());

        mockMvc.perform(
                        get("/api/v1/research-projects/shared")
                                .session(session)
                )
                .andExpect(status().isOk());
        mockMvc.perform(
                        get("/api/v1/project-invitations/sent")
                                .session(session)
                )
                .andExpect(status().isOk());

        UUID unknownProjectId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/responsibilities", unknownProjectId)
                        .session(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/tasks", unknownProjectId)
                        .session(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/contributions", unknownProjectId)
                        .session(session))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/research-projects/{projectId}/working-agreements/versions", unknownProjectId)
                        .session(session))
                .andExpect(status().isNotFound());

    }

    @Test
    void projectInvitationSubmissionRequiresCsrfToken()
            throws Exception {

        TestAccount student = createAccount("STUDENT");
        MockHttpSession session = login(student);

        mockMvc.perform(
                        post("/api/v1/research-projects/{projectId}/invitations",
                                UUID.randomUUID())
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"inviteeUserId\":\"" + UUID.randomUUID() + "\"}")
                )
                .andExpect(status().isForbidden());
    }

    private TestAccount createAccount(String roleCode) {

        TestAccount account = transactionTemplate.execute(status -> {

            String username = "oasi" + UUID.randomUUID()
                    .toString()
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

    private void grantAdditionalRole(TestAccount account, String roleCode) {

        transactionTemplate.executeWithoutResult(status -> {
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
