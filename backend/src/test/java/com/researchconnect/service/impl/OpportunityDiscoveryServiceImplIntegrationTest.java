package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDiscoveryPageResponse;
import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityFocusArea;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityRequirementType;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.service.OpportunityDiscoveryService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OpportunityDiscoveryServiceImplIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private OpportunityDiscoveryService discoveryService;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Opportunity discovery integration tests must never run against a development or production database."
        );
    }

    @Test
    void searchAppliesCampusVisibilityKeywordAreaStageAndPaginationFilters() {
        User reviewer = createUserWithRole("opportunity-discovery-reviewer", "ADMIN", AccountStatus.ACTIVE);
        ResearcherFixture viewer = createVerifiedResearcher(
                "opportunity-discovery-viewer", reviewer, ProfileVisibility.PRIVATE
        );
        ResearcherFixture creator = createVerifiedResearcher(
                "opportunity-discovery-creator", reviewer, ProfileVisibility.PRIVATE
        );

        createOpportunity(
                creator,
                "Learning Systems Research Campaign",
                "Artificial Intelligence",
                OpportunityProjectStage.ANALYSIS,
                OpportunityStatus.OPEN,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.STANDARD,
                "Research Assistant",
                "PyTorch"
        );
        createOpportunity(
                creator,
                "Secure Campus Infrastructure Study",
                "Computer Security",
                OpportunityProjectStage.PLANNING,
                OpportunityStatus.OPEN,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.STANDARD,
                "Security Researcher",
                "Threat Modeling"
        );
        createOpportunity(
                creator,
                "Private Research Campaign",
                "Computer Security",
                OpportunityProjectStage.PLANNING,
                OpportunityStatus.OPEN,
                OpportunityVisibility.PRIVATE,
                OpportunityConfidentialityLevel.STANDARD,
                "Private Role",
                "Private Requirement"
        );
        createOpportunity(
                creator,
                "Confidential Research Campaign",
                "Artificial Intelligence",
                OpportunityProjectStage.ANALYSIS,
                OpportunityStatus.OPEN,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.CONFIDENTIAL,
                "Confidential Role",
                "Confidential Requirement"
        );
        createOpportunity(
                creator,
                "Paused Research Campaign",
                "Artificial Intelligence",
                OpportunityProjectStage.ANALYSIS,
                OpportunityStatus.PAUSED,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.STANDARD,
                "Paused Role",
                "Paused Requirement"
        );

        OpportunityDiscoveryPageResponse keywordByRole = discoveryService.searchOpportunities(
                viewer.user().getId(), "research assistant", null, null, 0, 20
        );
        OpportunityDiscoveryPageResponse keywordByRequirement = discoveryService.searchOpportunities(
                viewer.user().getId(), "pytorch", null, null, 0, 20
        );
        OpportunityDiscoveryPageResponse areaFiltered = discoveryService.searchOpportunities(
                viewer.user().getId(), null, "computer", null, 0, 20
        );
        OpportunityDiscoveryPageResponse stageFiltered = discoveryService.searchOpportunities(
                viewer.user().getId(), null, null, OpportunityProjectStage.PLANNING, 0, 20
        );
        OpportunityDiscoveryPageResponse firstPage = discoveryService.searchOpportunities(
                viewer.user().getId(), null, null, null, 0, 1
        );
        OpportunityDiscoveryPageResponse secondPage = discoveryService.searchOpportunities(
                viewer.user().getId(), null, null, null, 1, 1
        );

        assertEquals(1, keywordByRole.totalElements());
        assertEquals("Learning Systems Research Campaign", keywordByRole.content().get(0).title());
        assertEquals(1, keywordByRequirement.totalElements());
        assertEquals("Learning Systems Research Campaign", keywordByRequirement.content().get(0).title());
        assertEquals(1, areaFiltered.totalElements());
        assertEquals("Secure Campus Infrastructure Study", areaFiltered.content().get(0).title());
        assertEquals(1, stageFiltered.totalElements());
        assertEquals("Secure Campus Infrastructure Study", stageFiltered.content().get(0).title());
        assertEquals(2, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());
        assertEquals(1, firstPage.content().size());
        assertEquals(1, secondPage.content().size());
        assertTrue(firstPage.first());
        assertFalse(firstPage.last());
        assertTrue(secondPage.last());
        assertFalse(firstPage.content().get(0).id().equals(secondPage.content().get(0).id()));
    }

    @Test
    void detailsReturnRoleRequirementsAndDoNotExposePrivateCreatorIdentity() {
        User reviewer = createUserWithRole("opportunity-detail-reviewer", "ADMIN", AccountStatus.ACTIVE);
        ResearcherFixture viewer = createVerifiedResearcher(
                "opportunity-detail-viewer", reviewer, ProfileVisibility.PRIVATE
        );
        ResearcherFixture creator = createVerifiedResearcher(
                "opportunity-detail-private-creator", reviewer, ProfileVisibility.PRIVATE
        );

        ResearchOpportunity opportunity = createOpportunity(
                creator,
                "Privacy Safe Research Details",
                "Computer Science",
                OpportunityProjectStage.WRITING,
                OpportunityStatus.OPEN,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.STANDARD,
                "Research Assistant",
                "Python"
        );

        OpportunityDiscoveryResponse details = discoveryService.getOpportunityDetails(
                viewer.user().getId(), opportunity.getId()
        );

        assertEquals("Privacy Safe Research Details", details.title());
        assertEquals("Private researcher", details.creator().displayName());
        assertNull(details.creator().username());
        assertEquals(1, details.roles().size());
        assertEquals("Research Assistant", details.roles().get(0).roleName());
        assertEquals(1, details.roles().get(0).requirements().size());
        assertEquals("Python", details.roles().get(0).requirements().get(0).name());
        assertTrue(details.requirements().stream().anyMatch(item -> item.name().equals("Machine Learning")));
    }

    @Test
    void hiddenOpportunityDetailsAreNotDiscoverable() {
        User reviewer = createUserWithRole("opportunity-hidden-reviewer", "ADMIN", AccountStatus.ACTIVE);
        ResearcherFixture viewer = createVerifiedResearcher(
                "opportunity-hidden-viewer", reviewer, ProfileVisibility.PRIVATE
        );
        ResearcherFixture creator = createVerifiedResearcher(
                "opportunity-hidden-creator", reviewer, ProfileVisibility.PRIVATE
        );
        ResearchOpportunity hidden = createOpportunity(
                creator,
                "Private Opportunity Must Not Leak",
                "Computer Science",
                OpportunityProjectStage.PLANNING,
                OpportunityStatus.OPEN,
                OpportunityVisibility.CAMPUS,
                OpportunityConfidentialityLevel.STANDARD,
                "Private Role",
                "Private Skill"
        );
        hidden.setModerationStatus(OpportunityModerationStatus.HIDDEN);
        hidden.setModeratedAt(Instant.now());
        hidden.setModeratedBy(reviewer);
        entityManager.flush();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> discoveryService.getOpportunityDetails(viewer.user().getId(), hidden.getId())
        );
        assertEquals(HttpStatus.NOT_FOUND.value(), exception.getStatusCode().value());

        OpportunityDiscoveryPageResponse search = discoveryService.searchOpportunities(
                viewer.user().getId(), "private opportunity must not leak", null, null, 0, 20
        );
        assertEquals(0, search.totalElements(),
                "Hidden opportunities must be excluded from discovery search as well as detail lookup.");
    }

    @Test
    void discoveryRequiresAnActiveViewerWithCurrentVerifiedDiuAffiliation() {
        User pendingViewer = createUserWithRole(
                "opportunity-pending-viewer", "STUDENT", AccountStatus.ACTIVE
        );
        createAffiliation(pendingViewer, null, AffiliationVerificationStatus.PENDING, true);

        assertThrows(
                AccessDeniedException.class,
                () -> discoveryService.searchOpportunities(
                        pendingViewer.getId(), null, null, null, 0, 20
                )
        );

    }

    @Test
    void searchRejectsNegativePageNumbers() {
        ResearcherFixture viewer = createVerifiedViewer("opportunity-negative-page-viewer");
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> discoveryService.searchOpportunities(
                        viewer.user().getId(), null, null, null, -1, 20
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    @Test
    void searchRejectsPageSizesAboveFifty() {
        ResearcherFixture viewer = createVerifiedViewer("opportunity-oversized-page-viewer");
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> discoveryService.searchOpportunities(
                        viewer.user().getId(), null, null, null, 0, 51
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    @Test
    void searchRejectsTermsLongerThanOneHundredTwentyCharacters() {
        ResearcherFixture viewer = createVerifiedViewer("opportunity-long-keyword-viewer");
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> discoveryService.searchOpportunities(
                        viewer.user().getId(), "x".repeat(121), null, null, 0, 20
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    @Test
    void searchRejectsControlCharacters() {
        ResearcherFixture viewer = createVerifiedViewer("opportunity-control-keyword-viewer");
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> discoveryService.searchOpportunities(
                        viewer.user().getId(), Character.toString((char) 1) + "unsafe", null, null, 0, 20
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
    }

    private ResearchOpportunity createOpportunity(
            ResearcherFixture creator,
            String title,
            String researchArea,
            OpportunityProjectStage projectStage,
            OpportunityStatus status,
            OpportunityVisibility visibility,
            OpportunityConfidentialityLevel confidentiality,
            String roleName,
            String roleRequirement
    ) {
        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setCreator(creator.user());
        opportunity.setCreatorAffiliation(creator.affiliation());
        opportunity.setTitle(title);
        opportunity.setSummary("A public discovery summary for " + title + ".");
        opportunity.setResearchArea(researchArea);
        opportunity.setProjectStage(projectStage);
        opportunity.setConfidentialityLevel(confidentiality);
        opportunity.setVisibility(visibility);
        opportunity.setStatus(status);
        opportunity.setPublishedAt(Instant.now());
        opportunity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(opportunity);
        entityManager.flush();

        OpportunityRole role = new OpportunityRole();
        role.setOpportunity(opportunity);
        role.setRoleName(roleName);
        role.setDescription("Role description for " + roleName + ".");
        role.setResponsibilities("Contribute to the research work.");
        role.setOpeningsTotal(2);
        role.setFilledOpenings(0);
        role.setDisplayOrder(0);
        entityManager.persist(role);

        OpportunityFocusArea generalRequirement = new OpportunityFocusArea();
        generalRequirement.setOpportunity(opportunity);
        generalRequirement.setRequirementType(OpportunityRequirementType.RESEARCH_TOPIC);
        generalRequirement.setName("Machine Learning");
        generalRequirement.setDisplayOrder(0);
        entityManager.persist(generalRequirement);

        OpportunityFocusArea roleFocus = new OpportunityFocusArea();
        roleFocus.setOpportunity(opportunity);
        roleFocus.setOpportunityRole(role);
        roleFocus.setRequirementType(OpportunityRequirementType.REQUIRED_SKILL);
        roleFocus.setName(roleRequirement);
        roleFocus.setDisplayOrder(0);
        entityManager.persist(roleFocus);
        entityManager.flush();

        return opportunity;
    }

    private ResearcherFixture createVerifiedViewer(String usernamePrefix) {
        User reviewer = createUserWithRole(
                "reviewer-" + usernamePrefix, "ADMIN", AccountStatus.ACTIVE
        );
        return createVerifiedResearcher(usernamePrefix, reviewer, ProfileVisibility.PRIVATE);
    }

    private ResearcherFixture createVerifiedResearcher(
            String usernamePrefix,
            User reviewer,
            ProfileVisibility profileVisibility
    ) {
        User user = createUserWithRole(usernamePrefix, "STUDENT", AccountStatus.ACTIVE);

        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(user);
        profile.setDisplayName("Display name for " + user.getUsername());
        profile.setBiography("Opportunity discovery integration profile.");
        profile.setProfileVisibility(profileVisibility);
        entityManager.persist(profile);

        Affiliation affiliation = createAffiliation(
                user, reviewer, AffiliationVerificationStatus.VERIFIED, true
        );
        return new ResearcherFixture(user, affiliation);
    }

    private Affiliation createAffiliation(
            User user,
            User reviewer,
            AffiliationVerificationStatus verificationStatus,
            boolean current
    ) {
        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(AffiliationType.STUDENT);
        affiliation.setVerificationStatus(verificationStatus);
        affiliation.setCurrent(current);
        affiliation.setSubmittedAt(Instant.now());
        if (verificationStatus == AffiliationVerificationStatus.VERIFIED) {
            affiliation.setVerifiedAt(Instant.now());
            affiliation.setVerifiedBy(reviewer);
        }
        entityManager.persist(affiliation);
        entityManager.flush();

        if (verificationStatus == AffiliationVerificationStatus.VERIFIED) {
            VerificationRecord record = new VerificationRecord();
            record.setUser(user);
            record.setAffiliation(affiliation);
            record.setClaimType(VerificationClaimType.STUDENT_AFFILIATION);
            record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
            record.setStatus(VerificationStatus.VERIFIED);
            record.setReviewer(reviewer);
            record.setReviewedAt(Instant.now());
            entityManager.persist(record);
            entityManager.flush();
        }
        return affiliation;
    }

    private User createUserWithRole(
            String usernamePrefix,
            String roleCode,
            AccountStatus status
    ) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String safePrefix = usernamePrefix.substring(0, Math.min(usernamePrefix.length(), 23));
        String username = safePrefix + "-" + suffix;
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@opportunity-discovery.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(status);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();

        Role role = entityManager.find(Role.class, roleCode);
        assertTrue(role != null, "Role must exist from the base migration.");
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
        entityManager.flush();
        return user;
    }

    private record ResearcherFixture(User user, Affiliation affiliation) {
    }
}
