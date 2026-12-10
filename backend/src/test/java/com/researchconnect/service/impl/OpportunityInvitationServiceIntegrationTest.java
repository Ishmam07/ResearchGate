package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityInvitationCreateRequest;
import com.researchconnect.dto.OpportunityInvitationDecisionRequest;
import com.researchconnect.dto.OpportunityInvitationResponse;
import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityFocusArea;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.CollaborationEmailEventType;
import com.researchconnect.enums.NotificationDeliveryStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityRequirementType;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.CollaborationEmailOutboxRepository;
import com.researchconnect.repository.OpportunityInvitationRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.service.OpportunityApplicationService;
import com.researchconnect.service.OpportunityInvitationService;
import com.researchconnect.service.ResearchProjectService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OpportunityInvitationServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OpportunityInvitationService invitationService;

    @Autowired
    private OpportunityApplicationService applicationService;

    @Autowired
    private ResearchProjectService projectService;

    @Autowired
    private OpportunityInvitationRepository invitationRepository;

    @Autowired
    private OpportunityRoleRepository roleRepository;

    @Autowired
    private ResearchOpportunityRepository opportunityRepository;

    @Autowired
    private ResearchProjectMemberRepository projectMemberRepository;

    @Autowired
    private CollaborationEmailOutboxRepository outboxRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();
        assertEquals(
                "researchconnect_test",
                databaseName,
                "Integration tests must never run against the development database."
        );
    }

    @Test
    void inviteeCanReadFullPrivateOpportunityAndAcceptInvitation() {
        Fixture fixture = createFixture(1, ProfileVisibility.CAMPUS);

        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );

        assertEquals(OpportunityInvitationStatus.PENDING, sent.status());
        assertEquals("Research Design and Data Collection", sent.opportunity().expectedTasks());
        assertEquals("Private protocol details", sent.opportunity().dataAccessRestrictions());
        assertEquals(OpportunityVisibility.PRIVATE, sent.opportunity().visibility());
        assertEquals(OpportunityConfidentialityLevel.CONFIDENTIAL,
                sent.opportunity().confidentialityLevel());
        assertEquals("Research Assistant", sent.invitedRoleName());
        assertEquals(1, sent.opportunity().roles().size());
        assertEquals("Python", sent.opportunity().roles().get(0).requirements().get(0).name());

        OpportunityInvitationResponse inboxItem = invitationService.getMyInvitation(
                fixture.invitee().getId(),
                sent.id()
        );
        assertEquals(sent.id(), inboxItem.id());
        assertEquals(fixture.opportunity().getId(), inboxItem.opportunity().id());

        var inbox = invitationService.getMyInvitations(
                fixture.invitee().getId(),
                OpportunityInvitationStatus.PENDING,
                0,
                20
        );
        assertEquals(1, inbox.totalElements());

        OpportunityInvitationResponse accepted = invitationService.decideInvitation(
                fixture.invitee().getId(),
                sent.id(),
                new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
        );

        assertEquals(OpportunityInvitationStatus.ACCEPTED, accepted.status());
        assertEquals(1, roleRepository.findById(fixture.role().getId())
                .orElseThrow().getFilledOpenings());
        assertEquals(OpportunityStatus.FILLED,
                opportunityRepository.findById(fixture.opportunity().getId())
                        .orElseThrow().getStatus());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_RECEIVED,
                NotificationDeliveryStatus.PENDING
        ));
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_DECIDED,
                NotificationDeliveryStatus.PENDING
        ));

        var creatorInvitations = invitationService.getOpportunityInvitations(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                OpportunityInvitationStatus.ACCEPTED,
                0,
                20
        );
        assertEquals(1, creatorInvitations.totalElements());
    }

    @Test
    void draftOpportunityCanSendInvitationButInviteeMustWaitUntilPublication() {
        Fixture fixture = createFixture(1, ProfileVisibility.CAMPUS);
        fixture.opportunity().setStatus(OpportunityStatus.DRAFT);
        fixture.opportunity().setPublishedAt(null);
        entityManager.flush();

        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );
        assertEquals(OpportunityInvitationStatus.PENDING, sent.status());
        assertEquals(OpportunityStatus.DRAFT, sent.opportunity().status());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.decideInvitation(
                        fixture.invitee().getId(),
                        sent.id(),
                        new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
                )
        );
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void acceptingInvitationForProjectLinkedOpportunityCreatesProjectMembership() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);
        ResearchProject project = new ResearchProject();
        project.setOwner(fixture.creator());
        project.setOwnerAffiliation(fixture.creatorAffiliation());
        project.setTitle("Linked Bengali Speech Research Project");
        project.setResearchGoal("Evaluate code-mixed speech recognition.");
        project.setResearchArea("Speech Recognition");
        project.setProjectStage(ResearchProjectStage.PLANNING);
        project.setStatus(ResearchProjectStatus.DRAFT);
        entityManager.persist(project);
        fixture.opportunity().setResearchProject(project);
        entityManager.flush();

        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );
        assertTrue(sent.opportunity().linkedToProject());
        assertEquals(0, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.getId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));

        OpportunityInvitationResponse accepted = invitationService.decideInvitation(
                fixture.invitee().getId(),
                sent.id(),
                new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
        );

        assertEquals(OpportunityInvitationStatus.ACCEPTED, accepted.status());
        assertEquals(1, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.getId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));
        List<ResearchProjectMember> activeMembers = projectMemberRepository.findActiveMembersByProjectId(project.getId());
        assertEquals(sent.id(), activeMembers.get(0).getOpportunityInvitation().getId());
        assertNull(activeMembers.get(0).getInvitation());
    }

    @Test
    void convertingOpportunityToProjectAddsPreviouslyAcceptedInviteesAsMembers() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);

        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );
        OpportunityInvitationResponse accepted = invitationService.decideInvitation(
                fixture.invitee().getId(),
                sent.id(),
                new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
        );
        assertEquals(OpportunityInvitationStatus.ACCEPTED, accepted.status());

        // The Opportunity was standalone when accepted, so no Project membership
        // existed yet. Conversion must seed the already-accepted invitee.
        ResearchProjectResponse project = projectService.createProject(
                fixture.creator().getId(),
                new ResearchProjectCreateRequest(
                        fixture.creatorAffiliation().getId(),
                        fixture.opportunity().getId(),
                        "Converted Opportunity Research Project",
                        "Add previously recruited researchers to the new workspace.",
                        "Speech Recognition",
                        ResearchProjectStage.PLANNING,
                        LocalDate.of(2027, 1, 1),
                        LocalDate.of(2027, 12, 31)
                )
        );

        assertEquals(1, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.id(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));
        List<ResearchProjectMember> activeMembers = projectMemberRepository
                .findActiveMembersByProjectId(project.id());
        assertEquals(1, activeMembers.size());
        assertEquals(sent.id(), activeMembers.get(0).getOpportunityInvitation().getId());
        assertEquals(fixture.opportunity().getId(), activeMembers.get(0).getOpportunity().getId());
        assertNull(activeMembers.get(0).getInvitation());
    }

    @Test
    void inviteeCanRejectAndCreatorReceivesDecisionOutboxEvent() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);
        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );

        OpportunityInvitationResponse rejected = invitationService.decideInvitation(
                fixture.invitee().getId(),
                sent.id(),
                new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.REJECTED)
        );

        assertEquals(OpportunityInvitationStatus.REJECTED, rejected.status());
        assertEquals(0, roleRepository.findById(fixture.role().getId())
                .orElseThrow().getFilledOpenings());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_DECIDED,
                NotificationDeliveryStatus.PENDING
        ));

        List<Map<String, Object>> auditRows = loadAuditRows(
                "opportunity_invitation_id", sent.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("PENDING", auditRows.get(0).get("to_status"));
        assertEquals(fixture.creator().getId(), auditRows.get(0).get("actor_user_id"));
        assertEquals("PENDING", auditRows.get(1).get("from_status"));
        assertEquals("REJECTED", auditRows.get(1).get("to_status"));
        assertEquals(fixture.invitee().getId(), auditRows.get(1).get("actor_user_id"));
    }

    @Test
    void creatorCanCancelPendingInvitationAndInviteeCanSeeCancellation() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);
        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );

        OpportunityInvitationResponse cancelled = invitationService.cancelInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                sent.id()
        );

        assertEquals(OpportunityInvitationStatus.CANCELLED, cancelled.status());
        assertEquals(OpportunityInvitationStatus.CANCELLED,
                invitationService.getMyInvitation(fixture.invitee().getId(), sent.id()).status());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_CANCELLED,
                NotificationDeliveryStatus.PENDING
        ));

        List<Map<String, Object>> auditRows = loadAuditRows(
                "opportunity_invitation_id", sent.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("PENDING", auditRows.get(0).get("to_status"));
        assertEquals("PENDING", auditRows.get(1).get("from_status"));
        assertEquals("CANCELLED", auditRows.get(1).get("to_status"));
        assertEquals(fixture.creator().getId(), auditRows.get(1).get("actor_user_id"));
    }

    @Test
    void pendingInvitationsDoNotReserveCapacityButAcceptingCannotOverbookRole() {
        Fixture fixture = createFixture(1, ProfileVisibility.CAMPUS);
        User secondInvitee = createResearcher(
                "second-invitee-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT"
        );
        createVerifiedAffiliation(secondInvitee, AffiliationType.STUDENT, fixture.admin());
        createProfile(secondInvitee, ProfileVisibility.PUBLIC);

        OpportunityInvitationResponse first = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );
        OpportunityInvitationResponse second = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(secondInvitee, fixture.role())
        );

        invitationService.decideInvitation(
                fixture.invitee().getId(),
                first.id(),
                new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.decideInvitation(
                        secondInvitee.getId(),
                        second.id(),
                        new OpportunityInvitationDecisionRequest(OpportunityInvitationStatus.ACCEPTED)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(OpportunityInvitationStatus.PENDING,
                invitationRepository.findById(second.id()).orElseThrow().getStatus());
        assertEquals(1, roleRepository.findById(fixture.role().getId())
                .orElseThrow().getFilledOpenings());
    }

    @Test
    void privateResearcherProfileCannotBeDirectlyInvited() {
        Fixture fixture = createFixture(1, ProfileVisibility.PRIVATE);

        assertThrows(
                AccessDeniedException.class,
                () -> invitationService.createInvitation(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        createRequest(fixture.invitee(), fixture.role())
                )
        );
        assertEquals(0, invitationRepository.count());
    }

    @Test
    void activeApplicationAndActiveInvitationAreMutuallyExclusive() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);

        // Applications are intentionally accepted only for OPEN, CAMPUS, STANDARD opportunities.
        // The shared invitation fixture defaults to PRIVATE/CONFIDENTIAL so that invitation-detail
        // privacy can be tested. Adapt this fixture to an application-eligible opportunity here.
        // Applications are intentionally accepted only for OPEN, CAMPUS, STANDARD opportunities.
        UUID opportunityId = fixture.opportunity().getId();

        fixture.opportunity().setStatus(OpportunityStatus.OPEN);
        fixture.opportunity().setVisibility(OpportunityVisibility.CAMPUS);
        fixture.opportunity().setConfidentialityLevel(
                OpportunityConfidentialityLevel.STANDARD
        );

        entityManager.flush();

// Detach all entities and reload the opportunity from the database.
        entityManager.clear();

        ResearchOpportunity reloadedOpportunity = entityManager.find(
                ResearchOpportunity.class,
                opportunityId
        );

        assertNotNull(reloadedOpportunity);
        assertEquals(OpportunityStatus.OPEN, reloadedOpportunity.getStatus());
        assertEquals(OpportunityVisibility.CAMPUS, reloadedOpportunity.getVisibility());
        assertEquals(
                OpportunityConfidentialityLevel.STANDARD,
                reloadedOpportunity.getConfidentialityLevel()
        );
        assertTrue(reloadedOpportunity.getApplicationDeadlineAt().isAfter(Instant.now()));

        applicationService.applyToOpportunity(
                fixture.invitee().getId(),
                fixture.opportunity().getId(),
                new OpportunityApplicationRequest(
                        fixture.inviteeAffiliation().getId(),
                        fixture.role().getId(),
                        "I am interested in this research project and can contribute the required skills."
                )
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.createInvitation(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        createRequest(fixture.invitee(), fixture.role())
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(0, invitationRepository.count());
    }

    @Test
    void duplicatePendingInvitationIsRejected() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);
        invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.createInvitation(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        createRequest(fixture.invitee(), fixture.role())
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(1, invitationRepository.count());
    }


    @Test
    void invitationDetailsAreVisibleOnlyToTheRecordedInviteeAndOwner() {
        Fixture fixture = createFixture(2, ProfileVisibility.CAMPUS);
        OpportunityInvitationResponse sent = invitationService.createInvitation(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                createRequest(fixture.invitee(), fixture.role())
        );
        User unrelatedResearcher = createResearcher(
                "unrelated-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT"
        );
        createVerifiedAffiliation(unrelatedResearcher, AffiliationType.STUDENT, fixture.admin());
        createProfile(unrelatedResearcher, ProfileVisibility.PUBLIC);

        ResponseStatusException invitationException = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.getMyInvitation(
                        unrelatedResearcher.getId(), sent.id()
                )
        );
        assertEquals(HttpStatus.NOT_FOUND, invitationException.getStatusCode());

        ResponseStatusException outgoingException = assertThrows(
                ResponseStatusException.class,
                () -> invitationService.getOpportunityInvitations(
                        unrelatedResearcher.getId(),
                        fixture.opportunity().getId(),
                        null,
                        0,
                        20
                )
        );
        assertEquals(HttpStatus.NOT_FOUND, outgoingException.getStatusCode());
    }

    @Test
    void administratorCannotReceiveAnOpportunityInvitation() {
        Fixture fixture = createFixture(1, ProfileVisibility.CAMPUS);
        User admin = createAdmin("admin-invitee-" + UUID.randomUUID().toString().substring(0, 8));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> invitationService.createInvitation(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        createRequest(admin, fixture.role())
                )
        );

        assertTrue(exception.getMessage().contains("Administrator"));
        assertEquals(0, invitationRepository.count());
    }

    private List<Map<String, Object>> loadAuditRows(
            String requestColumn,
            UUID requestId
    ) {
        entityManager.flush();
        return jdbcTemplate.queryForList(
                "SELECT from_status, to_status, actor_user_id, note "
                        + "FROM collaboration_request_audit_events "
                        + "WHERE " + requestColumn + " = ? "
                        + "ORDER BY occurred_at ASC, id ASC",
                requestId
        );
    }

    private Fixture createFixture(int openings, ProfileVisibility inviteeVisibility) {
        User admin = createAdmin("admin-" + UUID.randomUUID().toString().substring(0, 8));
        User creator = createResearcher(
                "creator-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT"
        );
        User invitee = createResearcher(
                "invitee-" + UUID.randomUUID().toString().substring(0, 8),
                "FACULTY"
        );

        Affiliation creatorAffiliation = createVerifiedAffiliation(
                creator, AffiliationType.STUDENT, admin
        );
        Affiliation inviteeAffiliation = createVerifiedAffiliation(
                invitee, AffiliationType.FACULTY, admin
        );
        createProfile(creator, ProfileVisibility.PRIVATE);
        createProfile(invitee, inviteeVisibility);

        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setCreator(creator);
        opportunity.setCreatorAffiliation(creatorAffiliation);
        opportunity.setTitle("Confidential Bengali-English Speech Research");
        opportunity.setSummary("A detailed summary of this private research invitation opportunity.");
        opportunity.setAbstractText("Full abstract shared only with a directly invited researcher.");
        opportunity.setProblemStatement("Improve code-mixed speech recognition under limited data.");
        opportunity.setResearchArea("Speech Recognition");
        opportunity.setProjectStage(OpportunityProjectStage.PLANNING);
        opportunity.setExpectedTasks("Research Design and Data Collection");
        opportunity.setExpectedDeliverables("An evaluated speech recognition baseline.");
        opportunity.setDataAccessRestrictions("Private protocol details");
        opportunity.setCreditExpectations("Contribution-based authorship discussion.");
        opportunity.setConfidentialityLevel(OpportunityConfidentialityLevel.CONFIDENTIAL);
        opportunity.setVisibility(OpportunityVisibility.PRIVATE);
        opportunity.setStatus(OpportunityStatus.OPEN);
        opportunity.setPublishedAt(Instant.now());
        opportunity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(opportunity);
        entityManager.flush();

        OpportunityRole role = new OpportunityRole();
        role.setOpportunity(opportunity);
        role.setRoleName("Research Assistant");
        role.setDescription("Assist with dataset preparation and evaluation.");
        role.setResponsibilities("Prepare data and run baseline experiments.");
        role.setOpeningsTotal(openings);
        role.setFilledOpenings(0);
        role.setDisplayOrder(0);
        entityManager.persist(role);
        entityManager.flush();

        OpportunityFocusArea requirement = new OpportunityFocusArea();
        requirement.setOpportunity(opportunity);
        requirement.setOpportunityRole(role);
        requirement.setRequirementType(OpportunityRequirementType.REQUIRED_SKILL);
        requirement.setName("Python");
        requirement.setDisplayOrder(0);
        entityManager.persist(requirement);
        entityManager.flush();

        return new Fixture(
                admin,
                creator,
                invitee,
                creatorAffiliation,
                inviteeAffiliation,
                opportunity,
                role
        );
    }

    private void createProfile(User user, ProfileVisibility visibility) {
        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(user);
        profile.setDisplayName("Researcher " + user.getUsername());
        profile.setBiography("Researcher profile for invitation integration testing.");
        profile.setProfileVisibility(visibility);
        entityManager.persist(profile);
    }

    private User createAdmin(String username) {
        User admin = createUser(username);
        grantRole(admin, "ADMIN");
        return admin;
    }

    private User createResearcher(String username, String roleCode) {
        User user = createUser(username);
        grantRole(user, roleCode);
        return user;
    }

    private User createUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@opportunity-invitation.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();
        return user;
    }

    private void grantRole(User user, String roleCode) {
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role, "Role must exist from the V1 migration.");
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
    }

    private Affiliation createVerifiedAffiliation(
            User user,
            AffiliationType type,
            User adminReviewer
    ) {
        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("CSE");
        affiliation.setAffiliationType(type);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.VERIFIED);
        affiliation.setCurrent(true);
        affiliation.setVerifiedAt(Instant.now());
        affiliation.setVerifiedBy(adminReviewer);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();

        VerificationRecord verificationRecord = new VerificationRecord();
        verificationRecord.setUser(user);
        verificationRecord.setAffiliation(affiliation);
        verificationRecord.setClaimType(type == AffiliationType.STUDENT
                ? VerificationClaimType.STUDENT_AFFILIATION
                : VerificationClaimType.FACULTY_AFFILIATION);
        verificationRecord.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        verificationRecord.setStatus(VerificationStatus.VERIFIED);
        verificationRecord.setReviewer(adminReviewer);
        verificationRecord.setReviewedAt(Instant.now());
        entityManager.persist(verificationRecord);
        entityManager.flush();
        return affiliation;
    }

    private OpportunityInvitationCreateRequest createRequest(User invitee, OpportunityRole role) {
        return new OpportunityInvitationCreateRequest(
                invitee.getId(),
                role.getId(),
                "Your research skills look relevant to this opportunity."
        );
    }

    private record Fixture(
            User admin,
            User creator,
            User invitee,
            Affiliation creatorAffiliation,
            Affiliation inviteeAffiliation,
            ResearchOpportunity opportunity,
            OpportunityRole role
    ) {
    }
}
