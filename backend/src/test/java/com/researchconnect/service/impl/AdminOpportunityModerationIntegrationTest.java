package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminOpportunityModerationAuditHistoryResponse;
import com.researchconnect.dto.AdminOpportunityModerationItem;
import com.researchconnect.dto.AdminOpportunityModerationPageResponse;
import com.researchconnect.dto.AdminOpportunityModerationRequest;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.OpportunityModerationAction;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminOpportunityModerationService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminOpportunityModerationIntegrationTest {

    private static final String QUEUE_URL = "/api/v1/admin/opportunities";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AdminOpportunityModerationService moderationService;

    @Autowired
    private MockMvc mockMvc;

    private String emailPrefix;
    private String usernamePrefix;
    private UUID adminId;
    private String adminUsername;
    private UUID ownerId;
    private UUID opportunityId;

    @BeforeEach
    void setUp() {
        String databaseName = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        assertEquals("researchconnect_test", databaseName,
                "Opportunity moderation integration tests must never use the development database.");

        String suffix = UUID.randomUUID().toString().replace("-", "");
        emailPrefix = "aom-it-" + suffix + "-";
        usernamePrefix = "aom" + suffix.substring(0, 7);
        adminId = createUser("admin", "ADMIN", AccountStatus.ACTIVE);
        adminUsername = usernameFor("admin", adminId);
        ownerId = createUser("owner", "STUDENT", AccountStatus.ACTIVE);
        UUID affiliationId = createAffiliation(ownerId);
        opportunityId = createOpportunity(ownerId, affiliationId, "Moderation integration opportunity");
    }

    @Test
    void hideRestoreAndRemoveTransitionsAreReasonedAuditedAndNeverHardDeleteTheOpportunity() {
        int emailOutboxBefore = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM collaboration_email_outbox", Integer.class
        );
        AdminOpportunityModerationItem hidden = moderationService.moderateOpportunity(
                adminId, opportunityId,
                new AdminOpportunityModerationRequest(OpportunityModerationAction.HIDE,
                        "The listing contains unsupported research claims.")
        );
        assertEquals(OpportunityModerationStatus.HIDDEN, hidden.moderationStatus());
        assertOwnerModerationNotification(
                "OPPORTUNITY_MODERATION_HIDDEN", "The listing contains unsupported research claims."
        );
        assertEquals("DRAFT", jdbcTemplate.queryForObject(
                "SELECT status FROM research_opportunities WHERE id = ?", String.class, opportunityId
        ), "Moderation must not overwrite the owner's recruitment lifecycle state.");

        AdminOpportunityModerationAuditHistoryResponse hideHistory =
                moderationService.getAuditHistory(adminId, opportunityId, 0, 20);
        assertEquals(1, hideHistory.totalElements());
        assertEquals("The listing contains unsupported research claims.", hideHistory.items().get(0).reason());
        assertEquals(adminUsername, hideHistory.items().get(0).actorUsername());

        AdminOpportunityModerationItem restored = moderationService.moderateOpportunity(
                adminId, opportunityId,
                new AdminOpportunityModerationRequest(OpportunityModerationAction.RESTORE,
                        "The owner corrected the unsupported claims and supplied evidence.")
        );
        assertEquals(OpportunityModerationStatus.VISIBLE, restored.moderationStatus());
        assertNull(restored.moderatedAt());
        assertOwnerModerationNotification(
                "OPPORTUNITY_MODERATION_RESTORED", "The owner corrected the unsupported claims and supplied evidence."
        );

        AdminOpportunityModerationItem removed = moderationService.moderateOpportunity(
                adminId, opportunityId,
                new AdminOpportunityModerationRequest(OpportunityModerationAction.REMOVE,
                        "The listing repeatedly violated the research opportunity policy.")
        );
        assertEquals(OpportunityModerationStatus.REMOVED, removed.moderationStatus());
        assertOwnerModerationNotification(
                "OPPORTUNITY_MODERATION_REMOVED", "The listing repeatedly violated the research opportunity policy."
        );
        assertEquals(emailOutboxBefore, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM collaboration_email_outbox", Integer.class
        ), "Admin moderation notifications must remain in-app only and must not enqueue email.");
        assertTrue(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM research_opportunities WHERE id = ?", Integer.class, opportunityId
        ) == 1, "Soft removal must retain the original opportunity row.");

        AdminOpportunityModerationAuditHistoryResponse allHistory =
                moderationService.getAuditHistory(adminId, opportunityId, 0, 20);
        assertEquals(3, allHistory.totalElements());
        assertEquals(OpportunityModerationAction.REMOVE, allHistory.items().get(0).action());
        assertThrows(ResponseStatusException.class, () -> moderationService.moderateOpportunity(
                adminId, opportunityId,
                new AdminOpportunityModerationRequest(OpportunityModerationAction.RESTORE,
                        "A removed opportunity cannot be restored through this workflow.")
        ));

        UUID auditEventId = allHistory.items().get(0).auditEventId();
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "UPDATE opportunity_moderation_audit_events SET reason = 'tampered audit record reason' WHERE id = ?",
                auditEventId
        ), "The database trigger must reject audit mutation.");
    }

    @Test
    void queueSearchAndModerationStateFiltersReturnOnlyMatchingOpportunities() {
        AdminOpportunityModerationPageResponse initial =
                moderationService.searchOpportunities(adminId, OpportunityModerationStatus.VISIBLE,
                        "moderation integration", 0, 20);
        assertTrue(initial.items().stream().anyMatch(item -> item.opportunityId().equals(opportunityId)));

        moderationService.moderateOpportunity(adminId, opportunityId,
                new AdminOpportunityModerationRequest(OpportunityModerationAction.HIDE,
                        "This listing requires review before being visible again."));

        AdminOpportunityModerationPageResponse hidden =
                moderationService.searchOpportunities(adminId, OpportunityModerationStatus.HIDDEN,
                        "moderation integration", 0, 20);
        assertEquals(1, hidden.totalElements());
        assertEquals(opportunityId, hidden.items().get(0).opportunityId());

        AdminOpportunityModerationPageResponse visible =
                moderationService.searchOpportunities(adminId, OpportunityModerationStatus.VISIBLE,
                        "moderation integration", 0, 20);
        assertTrue(visible.items().stream().noneMatch(item -> item.opportunityId().equals(opportunityId)));
    }

    @Test
    void moderationRequiresMeaningfulReasonAndAnActiveAdmin() {
        ResponseStatusException invalidReason = assertThrows(ResponseStatusException.class,
                () -> moderationService.moderateOpportunity(adminId, opportunityId,
                        new AdminOpportunityModerationRequest(OpportunityModerationAction.HIDE, "short")));
        assertEquals(400, invalidReason.getStatusCode().value());

        UUID ordinaryStudent = createUser("ordinary", "STUDENT", AccountStatus.ACTIVE);
        ResponseStatusException nonAdmin = assertThrows(ResponseStatusException.class,
                () -> moderationService.searchOpportunities(ordinaryStudent, null, null, 0, 20));
        assertEquals(403, nonAdmin.getStatusCode().value());

        UUID inactiveAdmin = createUser("inactive-admin", "ADMIN", AccountStatus.DEACTIVATED);
        ResponseStatusException inactive = assertThrows(ResponseStatusException.class,
                () -> moderationService.searchOpportunities(inactiveAdmin, null, null, 0, 20));
        assertEquals(403, inactive.getStatusCode().value());
    }

    @Test
    void adminEndpointsRequireAnAdminSessionAndCsrfForModerationWrites() throws Exception {
        mockMvc.perform(get(QUEUE_URL))
                .andExpect(status().is4xxClientError());

        MockHttpSession studentSession = sessionFor(ownerId, usernameFor("owner", ownerId), "STUDENT");
        mockMvc.perform(get(QUEUE_URL).session(studentSession))
                .andExpect(status().isForbidden());

        MockHttpSession adminSession = sessionFor(adminId, adminUsername, "ADMIN");
        mockMvc.perform(get(QUEUE_URL).session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        mockMvc.perform(patch(QUEUE_URL + "/" + opportunityId + "/moderation")
                        .session(adminSession)
                        .contentType("application/json")
                        .content("{\"action\":\"HIDE\",\"reason\":\"The submitted listing requires a policy review.\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch(QUEUE_URL + "/" + opportunityId + "/moderation")
                        .session(adminSession)
                        .with(csrf())
                        .contentType("application/json")
                        .content("{\"action\":\"HIDE\",\"reason\":\"The submitted listing requires a policy review.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.moderationStatus").value("HIDDEN"));

        mockMvc.perform(get(QUEUE_URL + "/" + opportunityId + "/moderation-audit-events").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("HIDE"));
    }


    private void assertOwnerModerationNotification(String notificationType, String expectedReason) {
        // Ensure pending JPA inserts are visible to the direct JDBC assertions.
        entityManager.flush();
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM in_app_notifications WHERE recipient_user_id = ? AND notification_type = ? AND resource_type = 'OPPORTUNITY' AND resource_id = ?",
                Integer.class, ownerId, notificationType, opportunityId
        ));
        String notificationTitle = jdbcTemplate.queryForObject(
                "SELECT title FROM in_app_notifications WHERE recipient_user_id = ? AND notification_type = ? AND resource_id = ?",
                String.class, ownerId, notificationType, opportunityId
        );
        String notificationBody = jdbcTemplate.queryForObject(
                "SELECT body FROM in_app_notifications WHERE recipient_user_id = ? AND notification_type = ? AND resource_id = ?",
                String.class, ownerId, notificationType, opportunityId
        );
        UUID notificationActor = jdbcTemplate.queryForObject(
                "SELECT actor_user_id FROM in_app_notifications WHERE recipient_user_id = ? AND notification_type = ? AND resource_id = ?",
                UUID.class, ownerId, notificationType, opportunityId
        );
        assertTrue(notificationTitle.contains("Moderation integration opportunity"));
        assertTrue(notificationBody.contains(expectedReason));
        assertEquals(adminId, notificationActor);
    }

    private UUID createUser(String label, String roleCode, AccountStatus status) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO users (id, username, email, password_hash, account_status, email_verified_at, credential_version, version, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, 0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                id, usernameFor(label, id), emailPrefix + label + "-" + id + "@integration.researchconnect.test",
                "admin-opportunity-moderation-test-password-hash", status.name(),
                java.sql.Timestamp.from(Instant.now())
        );
        jdbcTemplate.update(
                "INSERT INTO user_roles (user_id, role_code, granted_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                id, roleCode
        );
        return id;
    }

    private String usernameFor(String label, UUID id) {
        return usernamePrefix + label + id.toString().replace("-", "").substring(0, 5);
    }

    private UUID createAffiliation(UUID userId) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO affiliations (id, user_id, institution_code, institution_name, affiliation_type, verification_status, is_current, submitted_at, verification_document_attempts, version, created_at, updated_at) VALUES (?, ?, 'DIU', 'Daffodil International University', 'STUDENT', 'PENDING', true, CURRENT_TIMESTAMP, 0, 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                id, userId
        );
        return id;
    }

    private UUID createOpportunity(UUID creatorId, UUID affiliationId, String title) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO research_opportunities (id, creator_user_id, creator_affiliation_id, title, summary, research_area, confidentiality_level, visibility, status, version, created_at, updated_at) VALUES (?, ?, ?, ?, 'Integration-test moderation sample listing for trust and safety review.', 'Computer Science', 'STANDARD', 'CAMPUS', 'DRAFT', 0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                id, creatorId, affiliationId, title
        );
        return id;
    }

    private MockHttpSession sessionFor(UUID userId, String username, String role) {
        ResearchConnectUserDetails principal = new ResearchConnectUserDetails(
                userId, username, "not-used-by-this-session-fixture", 0L,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), true, true
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()
        ));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
        return session;
    }
}
