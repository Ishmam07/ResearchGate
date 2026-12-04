
package com.researchconnect.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResearchProjectControllerIntegrationTest {

    private static final String LOGIN_URL = "/api/v1/auth/login";
    private static final String CSRF_URL = "/api/v1/auth/csrf";

    private static final String PROJECTS_URL =
            "/api/v1/research-projects";

    private static final String TEST_PASSWORD =
            "ResearchConnect-Project-Test-Password-2026!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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


    // =====================================================
    // TEST SETUP
    // =====================================================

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
                "Project controller tests must never use the development database."
        );

        emailPrefix = "research-project-controller-"
                + UUID.randomUUID()
                .toString()
                .replace("-", "");
    }


    // =====================================================
    // TEST CLEANUP
    // =====================================================

    @AfterEach
    void cleanUp() {

        if (emailPrefix == null) {
            return;
        }

        String emailPattern =
                emailPrefix + "-%@integration.researchconnect.test";

        jdbcTemplate.update(
                """
                DELETE FROM research_project_milestones
                WHERE project_id IN (
                    SELECT project.id
                    FROM research_projects project
                    JOIN users account
                      ON account.id = project.owner_user_id
                    WHERE account.email LIKE ?
                )
                """,
                emailPattern
        );

        // Opportunity rows point to Project rows in the Project-first flow,
        // while Projects point back to their originating Opportunity in the
        // recruitment-first flow. Break the reverse source link first, then
        // delete Opportunity records before the Projects they reference.
        jdbcTemplate.update(
                """
                DELETE FROM opportunity_invitations
                WHERE opportunity_id IN (
                    SELECT id FROM research_opportunities
                    WHERE creator_user_id IN (SELECT id FROM users WHERE email LIKE ?)
                )
                """,
                emailPattern
        );
        jdbcTemplate.update(
                """
                DELETE FROM opportunity_applications
                WHERE opportunity_id IN (
                    SELECT id FROM research_opportunities
                    WHERE creator_user_id IN (SELECT id FROM users WHERE email LIKE ?)
                )
                """,
                emailPattern
        );
        jdbcTemplate.update(
                """
                UPDATE research_projects
                SET source_opportunity_id = NULL
                WHERE source_opportunity_id IN (
                    SELECT id FROM research_opportunities
                    WHERE creator_user_id IN (SELECT id FROM users WHERE email LIKE ?)
                )
                """,
                emailPattern
        );
        jdbcTemplate.update(
                """
                DELETE FROM research_opportunities
                WHERE creator_user_id IN (
                    SELECT id FROM users WHERE email LIKE ?
                )
                """,
                emailPattern
        );
        jdbcTemplate.update(
                """
                DELETE FROM research_projects
                WHERE owner_user_id IN (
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
                "DELETE FROM users WHERE email LIKE ?",
                emailPattern
        );
    }


    // =====================================================
    // FULL STUDENT PROJECT WORKFLOW
    // =====================================================

    @Test
    void studentCanManageProjectAndMilestonesThroughHttpApi()
            throws Exception {

        TestAccount student = createAccount("STUDENT");

        MockHttpSession session = login(student);

        CsrfSession csrf = fetchCsrf(session);

        // -------------------------------------------------
        // 1. CREATE PROJECT
        // -------------------------------------------------

        MvcResult createResult = mockMvc.perform(
                        post(PROJECTS_URL)
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createProjectBody(
                                        student.affiliationId()
                                ))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.projectStage").value("IDEA"))
                .andExpect(jsonPath("$.ownerUserId")
                        .value(student.userId().toString()))
                .andReturn();

        String createJson =
                createResult.getResponse().getContentAsString();

        UUID projectId = UUID.fromString(
                extractJsonField(createJson, "id")
        );

        long projectVersion =
                extractJsonLong(createJson, "version");


        // -------------------------------------------------
        // 2. GET PROJECT DETAILS
        // -------------------------------------------------

        mockMvc.perform(
                        get(PROJECTS_URL + "/" + projectId)
                                .session(session)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(projectId.toString()))
                .andExpect(jsonPath("$.title")
                        .value("Injection Molding Defect Analysis"));

        // -------------------------------------------------
        // 2A. CREATE PROJECT-LINKED RECRUITMENT DRAFT
        // -------------------------------------------------

        mockMvc.perform(
                        post(PROJECTS_URL + "/" + projectId + "/opportunities/drafts")
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "affiliationId": "%s",
                                            "title": "Collaborators for Injection Molding Research",
                                            "summary": "We are inviting collaborators to help analyze industrial defect patterns.",
                                            "abstractText": "A public recruitment brief for the project.",
                                            "problemStatement": "How can visual inspection improve defect detection?",
                                            "researchArea": "Computer Vision",
                                            "projectStage": "PLANNING",
                                            "expectedCommitmentHoursPerWeek": 4,
                                            "durationWeeks": 12,
                                            "expectedStartDate": "2027-02-01",
                                            "applicationDeadlineAt": "2027-01-31T18:00:00Z",
                                            "confidentialityLevel": "STANDARD",
                                            "visibility": "CAMPUS",
                                            "roles": [{
                                                "roleName": "Computer Vision Researcher",
                                                "description": "Assist with image review and evaluation.",
                                                "responsibilities": "Review samples and document experiments.",
                                                "openingsTotal": 1,
                                                "displayOrder": 0,
                                                "requirements": []
                                            }],
                                            "requirements": []
                                        }
                                        """.formatted(student.affiliationId()))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.researchProjectId").value(projectId.toString()));


        // -------------------------------------------------
        // 3. LIST MY PROJECTS
        // -------------------------------------------------

        mockMvc.perform(
                        get(PROJECTS_URL)
                                .session(session)
                                .param("page", "0")
                                .param("size", "20")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id")
                        .value(projectId.toString()));


        // -------------------------------------------------
        // 4. UPDATE PROJECT
        // -------------------------------------------------

        String updateBody = """
                {
                    "title": "Updated Injection Molding Research",
                    "researchGoal": "Analyze industrial defect patterns using collected images.",
                    "researchArea": "Computer Vision",
                    "projectStage": "PLANNING",
                    "targetStartDate": "2027-01-01",
                    "targetEndDate": "2027-12-31",
                    "expectedVersion": %d
                }
                """.formatted(projectVersion);

        MvcResult updateResult = mockMvc.perform(
                        put(PROJECTS_URL + "/" + projectId)
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateBody)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title")
                        .value("Updated Injection Molding Research"))
                .andExpect(jsonPath("$.projectStage")
                        .value("PLANNING"))
                .andReturn();

        long updatedProjectVersion =
                extractJsonLong(
                        updateResult.getResponse().getContentAsString(),
                        "version"
                );


        // -------------------------------------------------
        // 5. ACTIVATE PROJECT
        // -------------------------------------------------

        String activateBody = """
                {
                    "status": "ACTIVE",
                    "expectedVersion": %d
                }
                """.formatted(updatedProjectVersion);

        MvcResult activateResult = mockMvc.perform(
                        patch(PROJECTS_URL + "/" + projectId + "/status")
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(activateBody)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.activatedAt").isNotEmpty())
                .andReturn();

        // -------------------------------------------------
        // 6. CREATE MILESTONE
        // -------------------------------------------------

        MvcResult milestoneResult = mockMvc.perform(
                        post(PROJECTS_URL + "/" + projectId + "/milestones")
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "title": "Complete literature review",
                                            "description": "Review and document relevant research papers.",
                                            "dueDate": "2027-02-01",
                                            "displayOrder": 0
                                        }
                                        """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title")
                        .value("Complete literature review"))
                .andExpect(jsonPath("$.status")
                        .value("PLANNED"))
                .andReturn();

        String milestoneJson =
                milestoneResult.getResponse().getContentAsString();

        UUID milestoneId = UUID.fromString(
                extractJsonField(milestoneJson, "id")
        );

        long milestoneVersion =
                extractJsonLong(milestoneJson, "version");


        // -------------------------------------------------
        // 7. COMPLETE MILESTONE
        // -------------------------------------------------

        String milestoneUpdateBody = """
                {
                    "title": "Complete literature review",
                    "description": "Literature review completed and documented.",
                    "dueDate": "2027-02-01",
                    "status": "COMPLETED",
                    "displayOrder": 0,
                    "expectedVersion": %d
                }
                """.formatted(milestoneVersion);

        mockMvc.perform(
                        put(
                                PROJECTS_URL + "/" + projectId
                                        + "/milestones/" + milestoneId
                        )
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(milestoneUpdateBody)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(milestoneId.toString()))
                .andExpect(jsonPath("$.projectId")
                        .value(projectId.toString()))
                .andExpect(jsonPath("$.status")
                        .value("COMPLETED"))
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
    }


    // =====================================================
    // FACULTY ACCESS
    // =====================================================

    @Test
    void facultyCanCreateResearchProjectThroughHttpApi()
            throws Exception {

        TestAccount faculty = createAccount("FACULTY");

        MockHttpSession session = login(faculty);
        CsrfSession csrf = fetchCsrf(session);

        mockMvc.perform(
                        post(PROJECTS_URL)
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createProjectBody(
                                        faculty.affiliationId()
                                ))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ownerUserId")
                        .value(faculty.userId().toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }


    // =====================================================
    // ADMIN AUTHORIZATION
    // =====================================================

    @Test
    void administratorWithoutResearcherRoleCannotAccessProjects()
            throws Exception {

        TestAccount admin = createAccount("ADMIN");

        MockHttpSession session = login(admin);

        mockMvc.perform(
                        get(PROJECTS_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }


    @Test
    void mixedRoleAdministratorIsRejectedByProjectService()
            throws Exception {

        TestAccount mixedRoleAccount =
                createAccount("STUDENT");

        grantAdditionalRole(
                mixedRoleAccount,
                "ADMIN"
        );

        MockHttpSession session = login(mixedRoleAccount);

        mockMvc.perform(
                        get(PROJECTS_URL)
                                .session(session)
                )
                .andExpect(status().isForbidden());
    }


    // =====================================================
    // CSRF PROTECTION
    // =====================================================

    @Test
    void projectCreationRequiresCsrfToken()
            throws Exception {

        TestAccount student = createAccount("STUDENT");

        MockHttpSession session = login(student);

        mockMvc.perform(
                        post(PROJECTS_URL)
                                .session(session)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createProjectBody(
                                        student.affiliationId()
                                ))
                )
                .andExpect(status().isForbidden());
    }


    // =====================================================
    // REQUEST VALIDATION
    // =====================================================

    @Test
    void invalidProjectRequestReturnsBadRequest()
            throws Exception {

        TestAccount student = createAccount("STUDENT");

        MockHttpSession session = login(student);
        CsrfSession csrf = fetchCsrf(session);

        mockMvc.perform(
                        post(PROJECTS_URL)
                                .session(csrf.session())
                                .header(
                                        csrf.headerName(),
                                        csrf.token()
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}")
                )
                .andExpect(status().isBadRequest());
    }


    // =====================================================
    // ACCOUNT FIXTURES
    // =====================================================

    private TestAccount createAccount(String roleCode) {

        TestAccount account =
                transactionTemplate.execute(status -> {

                    String username = "rpci"
                            + UUID.randomUUID()
                            .toString()
                            .replace("-", "")
                            .substring(0, 12);

                    String email = emailPrefix + "-"
                            + username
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

                    Role role = entityManager.find(
                            Role.class,
                            roleCode
                    );

                    if (role == null) {
                        throw new IllegalStateException(
                                "Required role does not exist: " + roleCode
                        );
                    }

                    UserRole userRole = new UserRole();

                    userRole.setId(
                            new UserRoleId(user.getId(), roleCode)
                    );
                    userRole.setUser(user);
                    userRole.setRole(role);

                    entityManager.persist(userRole);
                    entityManager.flush();

                    UUID affiliationId = null;

                    if ("STUDENT".equals(roleCode)
                            || "FACULTY".equals(roleCode)) {

                        Affiliation affiliation =
                                new Affiliation();

                        affiliation.setUser(user);
                        affiliation.setInstitutionCode("DIU");
                        affiliation.setInstitutionName(
                                "Daffodil International University"
                        );
                        affiliation.setDepartmentName(
                                "Computer Science and Engineering"
                        );
                        affiliation.setProgramName("BSc in CSE");

                        affiliation.setAffiliationType(
                                "FACULTY".equals(roleCode)
                                        ? AffiliationType.FACULTY
                                        : AffiliationType.STUDENT
                        );

                        affiliation.setVerificationStatus(
                                AffiliationVerificationStatus.PENDING
                        );

                        affiliation.setCurrent(true);
                        affiliation.setSubmittedAt(Instant.now());

                        entityManager.persist(affiliation);
                        entityManager.flush();

                        affiliationId = affiliation.getId();
                    }

                    return new TestAccount(
                            user.getId(),
                            username,
                            affiliationId
                    );
                });

        return Objects.requireNonNull(account);
    }


    private void grantAdditionalRole(
            TestAccount account,
            String roleCode
    ) {

        transactionTemplate.executeWithoutResult(status -> {

            User user = entityManager.find(
                    User.class,
                    account.userId()
            );

            Role role = entityManager.find(
                    Role.class,
                    roleCode
            );

            if (user == null || role == null) {
                throw new IllegalStateException(
                        "User or role was not found while adding a test role."
                );
            }

            UserRole userRole = new UserRole();

            userRole.setId(
                    new UserRoleId(user.getId(), roleCode)
            );
            userRole.setUser(user);
            userRole.setRole(role);

            entityManager.persist(userRole);
            entityManager.flush();
        });
    }


    // =====================================================
    // LOGIN AND CSRF HELPERS
    // =====================================================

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

        assertNotNull(authenticatedSession);

        return authenticatedSession;
    }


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

        assertNotNull(session);

        String json =
                result.getResponse().getContentAsString();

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


    // =====================================================
    // JSON HELPERS
    // =====================================================

    private String extractJsonField(
            String json,
            String fieldName
    ) {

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


    private long extractJsonLong(
            String json,
            String fieldName
    ) {
        try {
            // Parse the top-level response field rather than the first textual
            // occurrence. Project responses now contain nested Opportunity
            // versions before the Project's own version field.
            JsonNode root = objectMapper.readTree(json);
            JsonNode value = root.get(fieldName);

            if (value == null || !value.isNumber()) {
                throw new IllegalStateException(
                        "Top-level JSON numeric field was not found: " + fieldName
                );
            }

            return value.longValue();
        } catch (IllegalStateException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Could not parse top-level JSON numeric field: " + fieldName,
                    exception
            );
        }
    }


    // =====================================================
    // TEST RECORDS
    // =====================================================

    private String createProjectBody(UUID affiliationId) {

        return """
                {
                    "affiliationId": "%s",
                    "sourceOpportunityId": null,
                    "title": "Injection Molding Defect Analysis",
                    "researchGoal": "Study robust methods for identifying industrial product defects.",
                    "researchArea": "Manufacturing and Artificial Intelligence",
                    "projectStage": "IDEA",
                    "targetStartDate": "2027-01-01",
                    "targetEndDate": "2027-12-31"
                }
                """.formatted(affiliationId);
    }


    private record TestAccount(
            UUID userId,
            String username,
            UUID affiliationId
    ) {
    }


    private record CsrfSession(
            MockHttpSession session,
            String token,
            String headerName
    ) {
    }
}
