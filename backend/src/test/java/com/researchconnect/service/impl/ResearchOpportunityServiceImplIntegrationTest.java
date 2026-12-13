package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.dto.OpportunityRequirementRequest;
import com.researchconnect.dto.OpportunityRoleRequest;
import com.researchconnect.dto.OpportunityStatusUpdateRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityRequirementType;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.service.ResearchOpportunityService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResearchOpportunityServiceImplIntegrationTest {

    private static final String DIU_CODE = "DIU";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ResearchOpportunityService opportunityService;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Opportunity integration tests must never run against a development or production database."
        );
    }

    @Test
    void createsDraftWithRoleAndRequirementsAndScopesOwnerManagementPagination() {
        ResearcherFixture owner = createResearcher("opportunity-owner", "STUDENT", AccountStatus.ACTIVE);
        ResearcherFixture otherOwner = createResearcher("opportunity-other-owner", "FACULTY", AccountStatus.ACTIVE);

        OpportunityDraftResponse first = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "  Machine Learning Research Study  ", true)
        );
        OpportunityDraftResponse second = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Secure Systems Research Study", false)
        );
        opportunityService.createDraft(
                otherOwner.user().getId(),
                draftRequest(otherOwner.affiliation(), "Another Owner Research Study", false)
        );

        assertEquals(OpportunityStatus.DRAFT, first.status());
        assertEquals("Machine Learning Research Study", first.title());
        assertEquals(1, first.roles().size());
        assertEquals("Research Assistant", first.roles().get(0).roleName());
        assertTrue(first.roles().get(0).id() != null);
        assertEquals(1, first.roles().get(0).requirements().size());
        assertEquals("Python", first.roles().get(0).requirements().get(0).name());
        assertEquals(1, first.requirements().size());
        assertEquals("Statistics", first.requirements().get(0).name());

        OpportunityDraftResponse ownerRead = opportunityService.getMyDraft(
                owner.user().getId(), first.id()
        );
        assertEquals(first.id(), ownerRead.id());

        var firstPage = opportunityService.getMyOpportunities(
                owner.user().getId(), null, OpportunityStatus.DRAFT, 0, 1
        );
        var secondPage = opportunityService.getMyOpportunities(
                owner.user().getId(), null, OpportunityStatus.DRAFT, 1, 1
        );
        var openOnly = opportunityService.getMyOpportunities(
                owner.user().getId(), null, OpportunityStatus.OPEN, 0, 20
        );

        assertEquals(2, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());
        assertEquals(1, firstPage.content().size());
        assertEquals(1, secondPage.content().size());
        assertNotEquals(firstPage.content().get(0).id(), secondPage.content().get(0).id());
        assertEquals(0, openOnly.totalElements());
        assertNotEquals(first.id(), second.id());
    }

    @Test
    void fullDraftUpdatePreservesExistingRoleIdentityAndPatchChangesOnlySpecifiedFields() {
        ResearcherFixture owner = createResearcher("opportunity-update-owner", "STUDENT", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Original Research Opportunity", true)
        );
        UUID originalRoleId = created.roles().get(0).id();

        OpportunityDraftRequest replacement = new OpportunityDraftRequest(
                owner.affiliation().getId(),
                "Updated Research Opportunity",
                "Updated summary for the opportunity draft.",
                null,
                null,
                "Computer Science",
                OpportunityProjectStage.ANALYSIS,
                null,
                null,
                null,
                12,
                null,
                Instant.now().plusSeconds(86_400),
                null,
                null,
                OpportunityConfidentialityLevel.STANDARD,
                OpportunityVisibility.CAMPUS,
                List.of(new OpportunityRoleRequest(
                        originalRoleId,
                        "Research Assistant II",
                        "Updated role description",
                        "Support analysis and experiments",
                        3,
                        0,
                        List.of(new OpportunityRequirementRequest(
                                OpportunityRequirementType.REQUIRED_SKILL,
                                "Python",
                                0
                        ))
                )),
                List.of(new OpportunityRequirementRequest(
                        OpportunityRequirementType.RESEARCH_TOPIC,
                        "Statistical Learning",
                        0
                ))
        );

        OpportunityDraftResponse updated = opportunityService.updateDraft(
                owner.user().getId(), created.id(), replacement
        );

        assertEquals("Updated Research Opportunity", updated.title());
        assertEquals(originalRoleId, updated.roles().get(0).id());
        assertEquals("Research Assistant II", updated.roles().get(0).roleName());

        OpportunityDraftResponse patched = opportunityService.patchDraft(
                owner.user().getId(),
                created.id(),
                Map.of("summary", "Patched summary only.")
        );

        assertEquals("Updated Research Opportunity", patched.title());
        assertEquals("Patched summary only.", patched.summary());
        assertEquals(originalRoleId, patched.roles().get(0).id());
    }

    @Test
    void rejectsUnknownPatchFields() {
        ResearcherFixture owner = createResearcher("opportunity-patch-owner", "STUDENT", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Patch Validation Research Study", false)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.patchDraft(
                        owner.user().getId(), created.id(), Map.of("creatorId", UUID.randomUUID().toString())
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    @Test
    void anotherResearcherCannotReadAnOwnedOpportunity() {
        ResearcherFixture owner = createResearcher("opportunity-owner-private", "STUDENT", AccountStatus.ACTIVE);
        ResearcherFixture other = createResearcher("opportunity-reader-private", "FACULTY", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Owner Private Opportunity Draft", false)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.getMyOpportunity(other.user().getId(), created.id())
        );
        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());
    }

    @Test
    void anotherResearcherCannotUpdateAnOwnedOpportunity() {
        ResearcherFixture owner = createResearcher("opportunity-update-owner-private", "STUDENT", AccountStatus.ACTIVE);
        ResearcherFixture other = createResearcher("opportunity-update-reader-private", "FACULTY", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Owner Draft Update Boundary", false)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateDraft(
                        other.user().getId(),
                        created.id(),
                        draftRequest(other.affiliation(), "Attempted Unauthorized Update", false)
                )
        );
        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());
    }

    @Test
    void hiddenOrRemovedOpportunitiesCannotBeEditedPublishedOrReopenedByTheirOwner() {
        ResearcherFixture owner = createResearcher(
                "opportunity-moderated-owner", "STUDENT", AccountStatus.ACTIVE
        );
        ResearcherFixture moderator = createResearcher(
                "opportunity-moderation-admin", "ADMIN", AccountStatus.ACTIVE
        );
        OpportunityDraftResponse hiddenDraft = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Hidden Draft Must Stay Read Only", false)
        );
        ResearchOpportunity hiddenEntity = entityManager.find(ResearchOpportunity.class, hiddenDraft.id());
        hiddenEntity.setModerationStatus(OpportunityModerationStatus.HIDDEN);
        hiddenEntity.setModeratedAt(Instant.now());
        hiddenEntity.setModeratedBy(moderator.user());
        entityManager.flush();

        ResponseStatusException hiddenRead = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.getMyDraft(owner.user().getId(), hiddenDraft.id())
        );
        assertEquals(HttpStatus.CONFLICT.value(), hiddenRead.getStatusCode().value());

        ResponseStatusException hiddenUpdate = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateDraft(
                        owner.user().getId(), hiddenDraft.id(),
                        draftRequest(owner.affiliation(), "Attempted Hidden Draft Edit", false)
                )
        );
        assertEquals(HttpStatus.CONFLICT.value(), hiddenUpdate.getStatusCode().value());

        ResponseStatusException hiddenPublish = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.publishDraft(owner.user().getId(), hiddenDraft.id())
        );
        assertEquals(HttpStatus.CONFLICT.value(), hiddenPublish.getStatusCode().value());

        hiddenEntity.setStatus(OpportunityStatus.OPEN);
        hiddenEntity.setPublishedAt(Instant.now());
        hiddenEntity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.flush();
        ResponseStatusException hiddenLifecycle = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateMyOpportunityStatus(
                        owner.user().getId(), hiddenDraft.id(),
                        new OpportunityStatusUpdateRequest(OpportunityStatus.PAUSED, hiddenEntity.getVersion())
                )
        );
        assertEquals(HttpStatus.CONFLICT.value(), hiddenLifecycle.getStatusCode().value());

        OpportunityDraftResponse removedDraft = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Removed Draft Must Stay Read Only", false)
        );
        ResearchOpportunity removedEntity = entityManager.find(ResearchOpportunity.class, removedDraft.id());
        removedEntity.setModerationStatus(OpportunityModerationStatus.REMOVED);
        removedEntity.setModeratedAt(Instant.now());
        removedEntity.setModeratedBy(moderator.user());
        entityManager.flush();

        ResponseStatusException removedUpdate = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateDraft(
                        owner.user().getId(), removedDraft.id(),
                        draftRequest(owner.affiliation(), "Attempted Removed Draft Edit", false)
                )
        );
        assertEquals(HttpStatus.CONFLICT.value(), removedUpdate.getStatusCode().value());
    }

    @Test
    void statusLifecycleAcceptsOnlyDocumentedTransitions() {
        ResearcherFixture owner = createResearcher("opportunity-lifecycle-owner", "STUDENT", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Lifecycle Research Opportunity", false)
        );

        OpportunityDraftResponse cancelled = opportunityService.updateMyOpportunityStatus(
                owner.user().getId(),
                created.id(),
                new OpportunityStatusUpdateRequest(OpportunityStatus.CANCELLED, created.version())
        );
        assertEquals(OpportunityStatus.CANCELLED, cancelled.status());

        OpportunityDraftResponse archived = opportunityService.updateMyOpportunityStatus(
                owner.user().getId(),
                created.id(),
                new OpportunityStatusUpdateRequest(OpportunityStatus.ARCHIVED, cancelled.version())
        );
        assertEquals(OpportunityStatus.ARCHIVED, archived.status());
    }

    @Test
    void publishedOpportunityCanBePausedAndReopenedBeforeItsDeadline() {
        ResearcherFixture owner = createResearcher(
                "opportunity-pause-reopen-owner", "STUDENT", AccountStatus.ACTIVE
        );
        ResearchOpportunity persisted = new ResearchOpportunity();
        persisted.setCreator(owner.user());
        persisted.setCreatorAffiliation(owner.affiliation());
        persisted.setTitle("Pause and Reopen Research Campaign");
        persisted.setSummary("A published campaign used to verify lifecycle transitions.");
        persisted.setResearchArea("Computer Science");
        persisted.setProjectStage(OpportunityProjectStage.PLANNING);
        persisted.setConfidentialityLevel(OpportunityConfidentialityLevel.STANDARD);
        persisted.setVisibility(OpportunityVisibility.CAMPUS);
        persisted.setStatus(OpportunityStatus.OPEN);
        persisted.setPublishedAt(Instant.now());
        persisted.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(persisted);
        entityManager.flush();

        OpportunityDraftResponse current = opportunityService.getMyOpportunity(
                owner.user().getId(), persisted.getId()
        );
        OpportunityDraftResponse paused = opportunityService.updateMyOpportunityStatus(
                owner.user().getId(),
                current.id(),
                new OpportunityStatusUpdateRequest(OpportunityStatus.PAUSED, current.version())
        );
        OpportunityDraftResponse reopened = opportunityService.updateMyOpportunityStatus(
                owner.user().getId(),
                paused.id(),
                new OpportunityStatusUpdateRequest(OpportunityStatus.OPEN, paused.version())
        );

        assertEquals(OpportunityStatus.PAUSED, paused.status());
        assertEquals(OpportunityStatus.OPEN, reopened.status());
    }

    @Test
    void statusUpdateRejectsAStaleExpectedVersion() {
        ResearcherFixture owner = createResearcher("opportunity-stale-version-owner", "STUDENT", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Stale Version Research Opportunity", false)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateMyOpportunityStatus(
                        owner.user().getId(),
                        created.id(),
                        new OpportunityStatusUpdateRequest(
                                OpportunityStatus.CANCELLED,
                                created.version() + 1
                        )
                )
        );
        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
    }

    @Test
    void rejectsUnsupportedDraftStatusTransition() {
        ResearcherFixture owner = createResearcher("opportunity-invalid-transition-owner", "STUDENT", AccountStatus.ACTIVE);
        OpportunityDraftResponse created = opportunityService.createDraft(
                owner.user().getId(),
                draftRequest(owner.affiliation(), "Invalid Transition Research Study", false)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.updateMyOpportunityStatus(
                        owner.user().getId(),
                        created.id(),
                        new OpportunityStatusUpdateRequest(OpportunityStatus.PAUSED, created.version())
                )
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
    }

    @Test
    void administratorCannotCreateResearchOpportunities() {
        ResearcherFixture administrator = createResearcher(
                "opportunity-admin-blocked", "ADMIN", AccountStatus.ACTIVE
        );
        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> opportunityService.createDraft(
                        administrator.user().getId(),
                        draftRequest(administrator.affiliation(), "Admin Must Not Create Opportunity", false)
                )
        );
        assertTrue(exception.getMessage().contains("Administrator"));
    }

    @Test
    void suspendedResearcherCannotCreateResearchOpportunities() {
        ResearcherFixture suspended = createResearcher(
                "opportunity-suspended", "STUDENT", AccountStatus.SUSPENDED
        );
        assertThrows(
                AccessDeniedException.class,
                () -> opportunityService.createDraft(
                        suspended.user().getId(),
                        draftRequest(suspended.affiliation(), "Suspended User Opportunity", false)
                )
        );
    }

    private OpportunityDraftRequest draftRequest(
            Affiliation affiliation,
            String title,
            boolean includeRole
    ) {
        List<OpportunityRoleRequest> roles = includeRole
                ? List.of(new OpportunityRoleRequest(
                        "Research Assistant",
                        "Assist with study tasks",
                        "Collect and analyze research data",
                        2,
                        0,
                        List.of(new OpportunityRequirementRequest(
                                OpportunityRequirementType.REQUIRED_SKILL,
                                "Python",
                                0
                        ))
                ))
                : List.of();
        List<OpportunityRequirementRequest> requirements = includeRole
                ? List.of(new OpportunityRequirementRequest(
                        OpportunityRequirementType.RESEARCH_TOPIC,
                        "Statistics",
                        0
                ))
                : List.of();

        return new OpportunityDraftRequest(
                affiliation.getId(),
                title,
                "A sufficiently descriptive summary for the integration test.",
                null,
                null,
                "Computer Science",
                OpportunityProjectStage.PLANNING,
                null,
                null,
                null,
                12,
                null,
                Instant.now().plusSeconds(86_400),
                null,
                null,
                OpportunityConfidentialityLevel.STANDARD,
                OpportunityVisibility.CAMPUS,
                roles,
                requirements
        );
    }

    private ResearcherFixture createResearcher(
            String usernamePrefix,
            String roleCode,
            AccountStatus accountStatus
    ) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String safePrefix = usernamePrefix.substring(0, Math.min(usernamePrefix.length(), 23));
        String username = safePrefix + "-" + suffix;
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@research-opportunity.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(accountStatus);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();

        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role, "Role must exist from the base migration.");
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);

        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(
                "FACULTY".equals(roleCode) ? AffiliationType.FACULTY : AffiliationType.STUDENT
        );
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        affiliation.setCurrent(true);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();

        return new ResearcherFixture(user, affiliation);
    }

    private record ResearcherFixture(User user, Affiliation affiliation) {
    }
}
