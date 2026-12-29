package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityApplicationStatusRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityApplication;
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
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.DirectMessageConversationRepository;
import com.researchconnect.repository.DirectMessageRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.service.DirectMessageService;
import com.researchconnect.service.OpportunityApplicationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DirectMessageServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private OpportunityApplicationService applicationService;

    @Autowired
    private DirectMessageService directMessageService;

    @Autowired
    private DirectMessageConversationRepository conversationRepository;

    @Autowired
    private DirectMessageRepository messageRepository;

    @Autowired
    private OpportunityApplicationRepository applicationRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();
        assertEquals("researchconnect_test", databaseName,
                "Direct-message integration tests must never use a non-test database.");
    }

    @Test
    void acceptedApplicantAndOpportunityOwnerExchangeMessagesThatPersistAcrossPersistenceContextRefresh() {
        Fixture fixture = createAcceptedApplicationFixture();

        var applicantConversation = directMessageService.startConversation(
                fixture.applicant().getId(), fixture.applicationId());
        var ownerConversation = directMessageService.startConversation(
                fixture.owner().getId(), fixture.applicationId());

        assertEquals(applicantConversation.id(), ownerConversation.id());
        assertEquals(1, conversationRepository.countByApplication_Id(fixture.applicationId()));
        assertEquals(0, directMessageService.getUnreadMessageCount(fixture.owner().getId()));

        var sent = directMessageService.sendMessage(
                fixture.applicant().getId(), applicantConversation.id(),
                new com.researchconnect.dto.SendDirectMessageRequest("  Hello, thank you for accepting.  "));
        assertEquals("Hello, thank you for accepting.", sent.message().content());
        assertEquals(1, messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                applicantConversation.id(), fixture.owner().getId()));
        assertEquals(1, directMessageService.getUnreadMessageCount(fixture.owner().getId()));
        assertEquals(0, directMessageService.getUnreadMessageCount(fixture.applicant().getId()));

        entityManager.flush();
        entityManager.clear();

        var ownerHistory = directMessageService.getMessages(
                fixture.owner().getId(), applicantConversation.id(), 0, 50);
        assertEquals(1, ownerHistory.totalElements());
        assertEquals("Hello, thank you for accepting.", ownerHistory.content().get(0).content());
        assertEquals(fixture.applicant().getId(), ownerHistory.content().get(0).senderUserId());

        directMessageService.markConversationRead(fixture.owner().getId(), applicantConversation.id());
        entityManager.flush();
        entityManager.clear();
        assertEquals(0, messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                applicantConversation.id(), fixture.owner().getId()));
        assertEquals(0, directMessageService.getUnreadMessageCount(fixture.owner().getId()));
    }

    @Test
    void onlyTheAcceptedApplicantAndOpportunityOwnerCanAccessTheConversation() {
        Fixture fixture = createAcceptedApplicationFixture();
        var conversation = directMessageService.startConversation(
                fixture.applicant().getId(), fixture.applicationId());
        User outsider = createUser("outsider", "STUDENT");
        createVerifiedAffiliation(outsider, AffiliationType.STUDENT, fixture.admin());

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> directMessageService.getMessages(outsider.getId(), conversation.id(), 0, 20));
    }

    @Test
    void withdrawnOpportunityApplicationsNoLongerExposeConversationOrPresencePeer() {
        Fixture fixture = createAcceptedApplicationFixture();
        var conversation = directMessageService.startConversation(fixture.applicant().getId(), fixture.applicationId());

        OpportunityApplication application = applicationRepository.findById(fixture.applicationId()).orElseThrow();
        application.setStatus(OpportunityApplicationStatus.WITHDRAWN);
        entityManager.flush();

        assertEquals(0, directMessageService.getMyConversations(fixture.applicant().getId(), 0, 20)
                .content().size());
        assertEquals(0, conversationRepository.findPeerUsernames(fixture.applicant().getId()).size());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> directMessageService.getConversation(fixture.applicant().getId(), conversation.id()));
    }

    @Test
    void sendingIsBlockedWhenTheOtherParticipantNoLongerHasCurrentVerifiedAffiliation() {
        Fixture fixture = createAcceptedApplicationFixture();
        var conversation = directMessageService.startConversation(fixture.applicant().getId(), fixture.applicationId());
        fixture.ownerAffiliation().setCurrent(false);
        entityManager.flush();

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> directMessageService.sendMessage(fixture.applicant().getId(), conversation.id(),
                        new com.researchconnect.dto.SendDirectMessageRequest("This must not reach an ineligible peer.")));
        assertEquals(0, messageRepository.countByConversation_Id(conversation.id()));
    }

    @Test
    void conversationCannotStartBeforeApplicationAcceptance() {
        Fixture fixture = createSubmittedApplicationFixture();
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> directMessageService.startConversation(fixture.applicant().getId(), fixture.applicationId()));
        assertEquals(0, conversationRepository.count());
    }

    private Fixture createAcceptedApplicationFixture() {
        Fixture fixture = createSubmittedApplicationFixture();
        applicationService.updateApplicationStatus(
                fixture.owner().getId(), fixture.opportunityId(), fixture.applicationId(),
                new OpportunityApplicationStatusRequest(OpportunityApplicationStatus.ACCEPTED, "Accepted for collaboration."));
        return fixture;
    }

    private Fixture createSubmittedApplicationFixture() {
        User admin = createUser("reviewer", "ADMIN");
        User owner = createUser("owner", "STUDENT");
        User applicant = createUser("applicant", "STUDENT");
        Affiliation ownerAffiliation = createVerifiedAffiliation(owner, AffiliationType.STUDENT, admin);
        Affiliation applicantAffiliation = createVerifiedAffiliation(applicant, AffiliationType.STUDENT, admin);

        ResearcherProfile applicantProfile = new ResearcherProfile();
        applicantProfile.setUser(applicant);
        applicantProfile.setDisplayName("Direct Message Applicant");
        applicantProfile.setBiography("Private test profile for the accepted-application messaging workflow.");
        applicantProfile.setProfileVisibility(ProfileVisibility.PRIVATE);
        entityManager.persist(applicantProfile);
        entityManager.flush();

        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setCreator(owner);
        opportunity.setCreatorAffiliation(ownerAffiliation);
        opportunity.setTitle("Direct Messaging Integration Opportunity");
        opportunity.setSummary("A complete opportunity used to verify accepted-application messaging persistence.");
        opportunity.setResearchArea("Computer Science");
        opportunity.setProjectStage(OpportunityProjectStage.PLANNING);
        opportunity.setConfidentialityLevel(OpportunityConfidentialityLevel.STANDARD);
        opportunity.setVisibility(OpportunityVisibility.CAMPUS);
        opportunity.setStatus(OpportunityStatus.OPEN);
        opportunity.setPublishedAt(Instant.now());
        opportunity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(opportunity);
        entityManager.flush();

        OpportunityRole role = new OpportunityRole();
        role.setOpportunity(opportunity);
        role.setRoleName("Research Assistant");
        role.setOpeningsTotal(1);
        role.setFilledOpenings(0);
        role.setDisplayOrder(0);
        entityManager.persist(role);
        entityManager.flush();

        var application = applicationService.applyToOpportunity(
                applicant.getId(), opportunity.getId(),
                new OpportunityApplicationRequest(
                        applicantAffiliation.getId(), role.getId(),
                        "I can contribute to the research and evaluation work."));
        assertEquals(OpportunityApplicationStatus.SUBMITTED, application.status());
        assertNotNull(application.id());

        return new Fixture(admin, owner, applicant, ownerAffiliation, opportunity.getId(), application.id());
    }

    private User createUser(String prefix, String roleCode) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = new User();
        user.setUsername("dm" + suffix);
        user.setEmail(prefix + suffix + "@direct-message.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role, "Required role must exist: " + roleCode);
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
        entityManager.flush();
        return user;
    }

    private Affiliation createVerifiedAffiliation(User user, AffiliationType type, User admin) {
        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(type);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.VERIFIED);
        affiliation.setCurrent(true);
        affiliation.setVerifiedAt(Instant.now());
        affiliation.setVerifiedBy(admin);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();

        VerificationRecord record = new VerificationRecord();
        record.setUser(user);
        record.setAffiliation(affiliation);
        record.setClaimType(type == AffiliationType.STUDENT
                ? VerificationClaimType.STUDENT_AFFILIATION : VerificationClaimType.FACULTY_AFFILIATION);
        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(VerificationStatus.VERIFIED);
        record.setReviewer(admin);
        record.setReviewedAt(Instant.now());
        entityManager.persist(record);
        entityManager.flush();
        return affiliation;
    }

    private record Fixture(User admin, User owner, User applicant, Affiliation ownerAffiliation,
                           UUID opportunityId, UUID applicationId) {
    }
}
