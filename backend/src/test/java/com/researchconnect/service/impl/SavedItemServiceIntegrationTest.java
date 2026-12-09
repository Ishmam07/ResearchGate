
package com.researchconnect.service.impl;

import com.researchconnect.dto.SaveItemRequest;
import com.researchconnect.dto.SavedItemResponse;
import com.researchconnect.entity.Affiliation;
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
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.SavedItemType;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.SavedItemRepository;
import com.researchconnect.service.SavedItemService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SavedItemServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private SavedItemService savedItemService;

    @Autowired
    private SavedItemRepository savedItemRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Saved-item integration tests must never use the development database."
        );
    }

    @Test
    void savesResearcherAndOpportunityAndListsBothAfterPersistenceContextRefresh() {
        Fixture fixture = createFixture();

        User researcher = createUser("savedresearcher", "STUDENT");
        createProfile(
                researcher,
                "Public Saved Researcher",
                ProfileVisibility.PUBLIC
        );

        UUID opportunityId = createOpportunity(fixture);

        SavedItemResponse researcherSaved = savedItemService.saveItem(
                fixture.viewer().getId(),
                new SaveItemRequest(
                        SavedItemType.RESEARCHER,
                        researcher.getId()
                )
        );

        SavedItemResponse opportunitySaved = savedItemService.saveItem(
                fixture.viewer().getId(),
                new SaveItemRequest(
                        SavedItemType.OPPORTUNITY,
                        opportunityId
                )
        );

        assertEquals(SavedItemType.RESEARCHER, researcherSaved.itemType());
        assertEquals(researcher.getId(), researcherSaved.itemId());
        assertTrue(researcherSaved.itemAvailable());

        assertEquals(SavedItemType.OPPORTUNITY, opportunitySaved.itemType());
        assertEquals(opportunityId, opportunitySaved.itemId());
        assertTrue(opportunitySaved.itemAvailable());

        entityManager.flush();
        entityManager.clear();

        var savedPage = savedItemService.getMySavedItems(
                fixture.viewer().getId(),
                0,
                20
        );

        assertEquals(2, savedPage.totalElements());
        assertEquals(2, savedPage.content().size());

        assertTrue(savedPage.content().stream().anyMatch(item ->
                item.itemType() == SavedItemType.RESEARCHER
                        && item.itemId().equals(researcher.getId())
                        && item.itemAvailable()
        ));

        assertTrue(savedPage.content().stream().anyMatch(item ->
                item.itemType() == SavedItemType.OPPORTUNITY
                        && item.itemId().equals(opportunityId)
                        && item.itemAvailable()
        ));

        for (SavedItemResponse item : savedPage.content()) {
            savedItemService.removeSavedItem(
                    fixture.viewer().getId(),
                    item.id()
            );
        }

        assertEquals(
                0,
                savedItemService.getMySavedItems(
                        fixture.viewer().getId(),
                        0,
                        20
                ).totalElements()
        );
    }

    @Test
    void rejectsDuplicateSavedResearcher() {
        Fixture fixture = createFixture();

        User researcher = createUser("duplicateresearcher", "STUDENT");
        createProfile(
                researcher,
                "Duplicate Test Researcher",
                ProfileVisibility.PUBLIC
        );

        SaveItemRequest request = new SaveItemRequest(
                SavedItemType.RESEARCHER,
                researcher.getId()
        );

        savedItemService.saveItem(fixture.viewer().getId(), request);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> savedItemService.saveItem(
                        fixture.viewer().getId(),
                        request
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void rejectsDuplicateSavedOpportunity() {
        Fixture fixture = createFixture();
        UUID opportunityId = createOpportunity(fixture);

        SaveItemRequest request = new SaveItemRequest(
                SavedItemType.OPPORTUNITY,
                opportunityId
        );

        savedItemService.saveItem(fixture.viewer().getId(), request);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> savedItemService.saveItem(
                        fixture.viewer().getId(),
                        request
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void cannotSaveOwnResearcherProfile() {
        Fixture fixture = createFixture();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> savedItemService.saveItem(
                        fixture.viewer().getId(),
                        new SaveItemRequest(
                                SavedItemType.RESEARCHER,
                                fixture.viewer().getId()
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void cannotSavePrivateResearcherProfile() {
        Fixture fixture = createFixture();

        User researcher = createUser("privateresearcher", "STUDENT");
        createProfile(
                researcher,
                "Private Saved Researcher",
                ProfileVisibility.PRIVATE
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> savedItemService.saveItem(
                        fixture.viewer().getId(),
                        new SaveItemRequest(
                                SavedItemType.RESEARCHER,
                                researcher.getId()
                        )
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void previouslySavedResearcherBecomesUnavailableAfterProfileTurnsPrivate() {
        Fixture fixture = createFixture();

        User researcher = createUser("visibilityresearcher", "STUDENT");
        createProfile(
                researcher,
                "Initially Public Researcher",
                ProfileVisibility.PUBLIC
        );

        SavedItemResponse saved = savedItemService.saveItem(
                fixture.viewer().getId(),
                new SaveItemRequest(
                        SavedItemType.RESEARCHER,
                        researcher.getId()
                )
        );

        assertTrue(saved.itemAvailable());

        ResearcherProfile profile = entityManager.find(
                ResearcherProfile.class,
                researcher.getId()
        );

        assertNotNull(profile);

        profile.setProfileVisibility(ProfileVisibility.PRIVATE);

        entityManager.flush();
        entityManager.clear();

        var savedPage = savedItemService.getMySavedItems(
                fixture.viewer().getId(),
                0,
                20
        );

        assertEquals(1, savedPage.totalElements());

        SavedItemResponse unavailable = savedPage.content().get(0);

        assertFalse(unavailable.itemAvailable());
        assertEquals("No longer available", unavailable.title());
        assertEquals(researcher.getId(), unavailable.itemId());

        assertEquals(null, unavailable.ownerUserId());
        assertEquals(null, unavailable.ownerUsername());
        assertTrue(unavailable.researcherFocusAreas().isEmpty());
    }

    @Test
    void previouslySavedOpportunityBecomesUnavailableAfterClosing() {
        Fixture fixture = createFixture();
        UUID opportunityId = createOpportunity(fixture);

        SavedItemResponse saved = savedItemService.saveItem(
                fixture.viewer().getId(),
                new SaveItemRequest(
                        SavedItemType.OPPORTUNITY,
                        opportunityId
                )
        );

        assertTrue(saved.itemAvailable());

        ResearchOpportunity opportunity = entityManager.find(
                ResearchOpportunity.class,
                opportunityId
        );

        assertNotNull(opportunity);

        opportunity.setStatus(OpportunityStatus.PAUSED);

        entityManager.flush();
        entityManager.clear();

        var savedPage = savedItemService.getMySavedItems(
                fixture.viewer().getId(),
                0,
                20
        );

        assertEquals(1, savedPage.totalElements());

        SavedItemResponse unavailable = savedPage.content().get(0);

        assertFalse(unavailable.itemAvailable());
        assertEquals("No longer available", unavailable.title());
        assertEquals(opportunityId, unavailable.itemId());
        assertEquals(null, unavailable.ownerUserId());
        assertEquals(null, unavailable.ownerUsername());
    }

    @Test
    void cannotRemoveAnotherUsersSavedItem() {
        Fixture fixture = createFixture();

        User outsider = createUser("savedoutsider", "STUDENT");

        User researcher = createUser("ownershipresearcher", "STUDENT");
        createProfile(
                researcher,
                "Ownership Test Researcher",
                ProfileVisibility.PUBLIC
        );

        SavedItemResponse saved = savedItemService.saveItem(
                fixture.viewer().getId(),
                new SaveItemRequest(
                        SavedItemType.RESEARCHER,
                        researcher.getId()
                )
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> savedItemService.removeSavedItem(
                        outsider.getId(),
                        saved.id()
                )
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private Fixture createFixture() {
        User admin = createUser("savedreviewer", "ADMIN");

        User viewer = createUser("savedviewer", "STUDENT");
        Affiliation viewerAffiliation = createVerifiedAffiliation(
                viewer,
                admin
        );

        User owner = createUser("savedowner", "STUDENT");
        Affiliation ownerAffiliation = createVerifiedAffiliation(
                owner,
                admin
        );

        return new Fixture(
                admin,
                viewer,
                owner,
                viewerAffiliation,
                ownerAffiliation
        );
    }

    private User createUser(String prefix, String roleCode) {
        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        User user = new User();
        user.setUsername("si" + suffix);
        user.setEmail(prefix + suffix + "@saved-items.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());

        entityManager.persist(user);
        entityManager.flush();

        Role role = entityManager.find(Role.class, roleCode);

        assertNotNull(
                role,
                "Required role must exist: " + roleCode
        );

        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);

        entityManager.persist(userRole);
        entityManager.flush();

        return user;
    }

    private ResearcherProfile createProfile(
            User user,
            String displayName,
            ProfileVisibility visibility
    ) {
        ResearcherProfile profile = new ResearcherProfile();

        profile.setUser(user);
        profile.setDisplayName(displayName);
        profile.setBiography(
                "Integration test profile: " + displayName
        );
        profile.setProfileVisibility(visibility);

        entityManager.persist(profile);
        entityManager.flush();

        return profile;
    }

    private Affiliation createVerifiedAffiliation(
            User user,
            User admin
    ) {
        Affiliation affiliation = new Affiliation();

        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName(
                "Daffodil International University"
        );
        affiliation.setDepartmentName(
                "Computer Science and Engineering"
        );
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(AffiliationType.STUDENT);
        affiliation.setVerificationStatus(
                AffiliationVerificationStatus.VERIFIED
        );
        affiliation.setCurrent(true);
        affiliation.setVerifiedAt(Instant.now());
        affiliation.setVerifiedBy(admin);
        affiliation.setSubmittedAt(Instant.now());

        entityManager.persist(affiliation);
        entityManager.flush();

        VerificationRecord record = new VerificationRecord();

        record.setUser(user);
        record.setAffiliation(affiliation);
        record.setClaimType(
                VerificationClaimType.STUDENT_AFFILIATION
        );
        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(VerificationStatus.VERIFIED);
        record.setReviewer(admin);
        record.setReviewedAt(Instant.now());

        entityManager.persist(record);
        entityManager.flush();

        return affiliation;
    }

    private UUID createOpportunity(Fixture fixture) {
        ResearchOpportunity opportunity = new ResearchOpportunity();

        opportunity.setCreator(fixture.owner());
        opportunity.setCreatorAffiliation(
                fixture.ownerAffiliation()
        );
        opportunity.setTitle("Saved Items Integration Opportunity");
        opportunity.setSummary(
                "A public campus opportunity for Saved Items integration testing."
        );
        opportunity.setResearchArea("Computer Science");
        opportunity.setProjectStage(
                OpportunityProjectStage.PLANNING
        );
        opportunity.setConfidentialityLevel(
                OpportunityConfidentialityLevel.STANDARD
        );
        opportunity.setVisibility(OpportunityVisibility.CAMPUS);
        opportunity.setStatus(OpportunityStatus.OPEN);
        opportunity.setPublishedAt(Instant.now());
        opportunity.setApplicationDeadlineAt(
                Instant.now().plusSeconds(172800)
        );

        entityManager.persist(opportunity);
        entityManager.flush();

        return opportunity.getId();
    }

    private record Fixture(
            User admin,
            User viewer,
            User owner,
            Affiliation viewerAffiliation,
            Affiliation ownerAffiliation
    ) {
    }
}
