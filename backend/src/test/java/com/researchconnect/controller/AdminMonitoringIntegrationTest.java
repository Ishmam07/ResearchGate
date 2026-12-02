package com.researchconnect.controller;

import com.researchconnect.dto.AdminMonitoringOverviewResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminMonitoringService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminMonitoringIntegrationTest {

    private static final String OVERVIEW_URL =
            "/api/v1/admin/monitoring/overview";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AdminMonitoringService adminMonitoringService;

    @Autowired
    private MockMvc mockMvc;

    private String emailPrefix;
    private String usernamePrefix;
    private UUID adminId;
    private String adminUsername;

    @BeforeEach
    void setUp() {
        String databaseName = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );
        assertEquals(
                "researchconnect_test",
                databaseName,
                "Admin monitoring integration tests must never use the development database."
        );

        String suffix = UUID.randomUUID().toString().replace("-", "");
        emailPrefix = "admin-monitoring-it-" + suffix + "-";
        usernamePrefix = "am" + suffix.substring(0, 8);

        adminId = createUser("admin", AccountStatus.ACTIVE, "ADMIN");
        adminUsername = usernameFor("admin", adminId);
    }

    @AfterEach
    void cleanUp() {
        if (emailPrefix == null) {
            return;
        }

        String emailPattern = emailPrefix + "%";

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

        jdbcTemplate.update(
                "DELETE FROM research_opportunities WHERE creator_user_id IN " +
                        "(SELECT id FROM users WHERE email LIKE ?)",
                emailPattern
        );

        jdbcTemplate.update(
                "DELETE FROM users WHERE email LIKE ?",
                emailPattern
        );
    }

    @Test
    void overviewReturnsLiveAccountAffiliationOpportunityAndAuditMetrics() {
        AdminMonitoringOverviewResponse before =
                adminMonitoringService.getOverview(adminId);

        UUID studentId = createUser(
                "student",
                AccountStatus.DEACTIVATED,
                "STUDENT"
        );
        UUID facultyId = createUser(
                "faculty",
                AccountStatus.ACTIVE,
                "FACULTY"
        );
        UUID mixedStudentAdminId = createUser(
                "mixed",
                AccountStatus.ACTIVE,
                "STUDENT",
                "ADMIN"
        );

        UUID studentAffiliationId = createAffiliation(
                studentId,
                "STUDENT",
                "VERIFIED",
                true
        );
        UUID facultyAffiliationId = createAffiliation(
                facultyId,
                "FACULTY",
                "PENDING",
                true
        );

        // Historical/non-current affiliations must not enter current counts.
        createAffiliation(
                studentId,
                "STUDENT",
                "EXPIRED",
                false
        );

        createDraftOpportunity(facultyId, facultyAffiliationId);
        createLifecycleAuditEvent(adminId, adminUsername, studentId);

        AdminMonitoringOverviewResponse response =
                adminMonitoringService.getOverview(adminId);

        assertNotNull(response.generatedAt());

        assertEquals(
                before.accounts().students().total() + 2,
                response.accounts().students().total()
        );
        assertEquals(
                before.accounts().faculty().total() + 1,
                response.accounts().faculty().total()
        );
        assertEquals(
                before.accounts().administrators().total() + 1,
                response.accounts().administrators().total()
        );
        assertEquals(
                before.accounts().students().byStatus().get(AccountStatus.DEACTIVATED) + 1,
                response.accounts().students().byStatus().get(AccountStatus.DEACTIVATED)
        );

        assertEquals(
                before.affiliations().students().total() + 1,
                response.affiliations().students().total()
        );
        assertEquals(
                before.affiliations().students().byStatus().get(
                        AffiliationVerificationStatus.VERIFIED
                ) + 1,
                response.affiliations().students().byStatus().get(
                        AffiliationVerificationStatus.VERIFIED
                )
        );
        assertEquals(
                before.affiliations().faculty().total() + 1,
                response.affiliations().faculty().total()
        );
        assertEquals(
                before.affiliations().faculty().byStatus().get(
                        AffiliationVerificationStatus.PENDING
                ) + 1,
                response.affiliations().faculty().byStatus().get(
                        AffiliationVerificationStatus.PENDING
                )
        );

        assertEquals(
                before.opportunities().total() + 1,
                response.opportunities().total()
        );
        assertEquals(
                before.opportunities().byStatus().get(
                        OpportunityStatus.DRAFT
                ) + 1,
                response.opportunities().byStatus().get(
                        OpportunityStatus.DRAFT
                )
        );

        assertEquals(6, response.monthlyRegistrations().size());
        assertEquals(
                sumRegistrations(before.monthlyRegistrations()) + 3,
                sumRegistrations(response.monthlyRegistrations())
        );

        assertTrue(response.recentAdminActions().stream().anyMatch(action ->
                action.category().equals("ACCOUNT_LIFECYCLE")
                        && action.actionType().equals("ACCOUNT_DEACTIVATED")
                        && action.actorUsername().equals(adminUsername)
        ));

        // Sanity-check the mixed-role account was created for both cohorts.
        assertEquals(
                2,
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM user_roles WHERE user_id = ? " +
                                "AND role_code IN ('STUDENT', 'ADMIN')",
                        Integer.class,
                        mixedStudentAdminId
                )
        );
        assertNotNull(studentAffiliationId);
    }

    @Test
    void authenticatedActiveAdminCanLoadMonitoringOverview() throws Exception {
        ResearchConnectUserDetails principal = new ResearchConnectUserDetails(
                adminId,
                adminUsername,
                "not-used-by-this-session-fixture",
                0L,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")),
                true,
                true
        );
        SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
        securityContext.setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.getAuthorities()
                )
        );
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                securityContext
        );

        mockMvc.perform(get(OVERVIEW_URL).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accounts.administrators.total").exists())
                .andExpect(jsonPath("$.monthlyRegistrations.length()").value(6));
    }

    @Test
    void overviewRejectsNonAdminAndInactiveAdminAccounts() {
        UUID studentId = createUser(
                "nonadmin",
                AccountStatus.ACTIVE,
                "STUDENT"
        );
        UUID inactiveAdminId = createUser(
                "inactiveadmin",
                AccountStatus.DEACTIVATED,
                "ADMIN"
        );

        ResponseStatusException nonAdminException = assertThrows(
                ResponseStatusException.class,
                () -> adminMonitoringService.getOverview(studentId)
        );
        assertEquals(403, nonAdminException.getStatusCode().value());

        ResponseStatusException inactiveAdminException = assertThrows(
                ResponseStatusException.class,
                () -> adminMonitoringService.getOverview(inactiveAdminId)
        );
        assertEquals(403, inactiveAdminException.getStatusCode().value());
    }

    @Test
    void monitoringEndpointRequiresAuthentication() throws Exception {
        mockMvc.perform(get(OVERVIEW_URL))
                .andExpect(status().is4xxClientError());
    }

    private UUID createUser(
            String label,
            AccountStatus accountStatus,
            String... roleCodes
    ) {
        UUID userId = UUID.randomUUID();
        String username = usernameFor(label, userId);
        String email = emailPrefix + label + "-" + userId
                + "@integration.researchconnect.test";

        jdbcTemplate.update(
                """
                INSERT INTO users (
                    id, username, email, password_hash, account_status,
                    email_verified_at, credential_version, version,
                    created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, 0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """,
                userId,
                username,
                email,
                "monitoring-integration-test-password-hash",
                accountStatus.name(),
                java.sql.Timestamp.from(Instant.now())
        );

        for (String roleCode : roleCodes) {
            jdbcTemplate.update(
                    """
                    INSERT INTO user_roles (user_id, role_code, granted_at)
                    VALUES (?, ?, CURRENT_TIMESTAMP)
                    """,
                    userId,
                    roleCode
            );
        }

        return userId;
    }

    private String usernameFor(String label, UUID userId) {
        String idPart = userId.toString().replace("-", "").substring(0, 8);
        return usernamePrefix + label + idPart;
    }

    private UUID createAffiliation(
            UUID userId,
            String affiliationType,
            String verificationStatus,
            boolean current
    ) {
        UUID affiliationId = UUID.randomUUID();
        Instant verifiedAt = verificationStatus.equals("VERIFIED")
                ? Instant.now()
                : null;

        jdbcTemplate.update(
                """
                INSERT INTO affiliations (
                    id, user_id, institution_code, institution_name,
                    affiliation_type, verification_status, is_current,
                    verified_at, submitted_at, verification_document_attempts,
                    version, created_at, updated_at
                ) VALUES (
                    ?, ?, 'DIU', 'Daffodil International University',
                    ?, ?, ?, ?, CURRENT_TIMESTAMP, 0,
                    0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                affiliationId,
                userId,
                affiliationType,
                verificationStatus,
                current,
                verifiedAt == null ? null : java.sql.Timestamp.from(verifiedAt)
        );
        return affiliationId;
    }

    private void createDraftOpportunity(UUID creatorUserId, UUID creatorAffiliationId) {
        jdbcTemplate.update(
                """
                INSERT INTO research_opportunities (
                    id, creator_user_id, creator_affiliation_id,
                    title, confidentiality_level, visibility, status,
                    version, created_at, updated_at
                ) VALUES (
                    ?, ?, ?, 'Monitoring test draft',
                    'STANDARD', 'CAMPUS', 'DRAFT',
                    0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                )
                """,
                UUID.randomUUID(),
                creatorUserId,
                creatorAffiliationId
        );
    }

    private void createLifecycleAuditEvent(
            UUID actorUserId,
            String actorUsername,
            UUID targetUserId
    ) {
        jdbcTemplate.update(
                """
                INSERT INTO account_lifecycle_audit_events (
                    id, actor_user_id, target_user_id, actor_username_snapshot,
                    action_type, previous_status, new_status, reason, occurred_at
                ) VALUES (
                    ?, ?, ?, ?, 'ACCOUNT_DEACTIVATED',
                    'ACTIVE', 'DEACTIVATED', ?, CURRENT_TIMESTAMP
                )
                """,
                UUID.randomUUID(),
                actorUserId,
                targetUserId,
                actorUsername,
                "Monitoring integration fixture action"
        );
    }

    private long sumRegistrations(
            List<AdminMonitoringOverviewResponse.MonthlyRegistration> registrations
    ) {
        return registrations.stream()
                .mapToLong(AdminMonitoringOverviewResponse.MonthlyRegistration::registrations)
                .sum();
    }

}
