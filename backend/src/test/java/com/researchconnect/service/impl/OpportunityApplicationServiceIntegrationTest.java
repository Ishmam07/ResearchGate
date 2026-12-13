package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityApplicationResponse;
import com.researchconnect.dto.OpportunityApplicationStatusRequest;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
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
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.CollaborationEmailOutboxRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectInvitationRepository;
import com.researchconnect.service.OpportunityApplicationService;
import com.researchconnect.service.ResearchProjectService;
import com.researchconnect.service.ResearchProjectInvitationService;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class OpportunityApplicationServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private OpportunityApplicationService applicationService;

    @Autowired
    private OpportunityApplicationRepository applicationRepository;

    @Autowired
    private CollaborationEmailOutboxRepository collaborationEmailOutboxRepository;

    @Autowired
    private OpportunityRoleRepository roleRepository;

    @Autowired
    private ResearchOpportunityRepository opportunityRepository;

    @Autowired
    private ResearchProjectMemberRepository projectMemberRepository;

    @Autowired
    private ResearchProjectInvitationRepository projectInvitationRepository;

    @Autowired
    private ResearchProjectService projectService;

    @Autowired
    private ResearchProjectInvitationService projectInvitationService;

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
    void verifiedStudentCanApplyAndBothSidesCanReadTheirApplication() {

        Fixture fixture = createFixture(2);

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        assertNotNull(submitted.id());
        assertEquals(OpportunityApplicationStatus.SUBMITTED, submitted.status());
        assertEquals("applicant-", submitted.applicantUsername().substring(0, 10));
        assertEquals("Computer Science and Engineering", submitted.applicantDepartment());

        OpportunityApplicationResponse applicantView =
                applicationService.getMyApplication(
                        fixture.applicant().getId(),
                        submitted.id()
                );

        assertEquals(submitted.id(), applicantView.id());

        var applicantPage = applicationService.getMyApplications(
                fixture.applicant().getId(),
                OpportunityApplicationStatus.SUBMITTED,
                0,
                20
        );
        assertEquals(1, applicantPage.totalElements());
        assertEquals(submitted.id(), applicantPage.content().get(0).id());

        var creatorPage = applicationService.getOpportunityApplications(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                OpportunityApplicationStatus.SUBMITTED,
                0,
                20
        );

        assertEquals(1, creatorPage.totalElements());
        assertEquals(submitted.id(), creatorPage.content().get(0).id());

        var receivedInbox = applicationService.getReceivedApplications(
                fixture.creator().getId(),
                OpportunityApplicationStatus.SUBMITTED,
                0,
                20
        );

        assertEquals(1, receivedInbox.totalElements());
        assertEquals(submitted.id(), receivedInbox.content().get(0).id());
        assertEquals("applicant-", receivedInbox.content().get(0)
                .applicantUsername().substring(0, 10));
    }


    @Test
    void receivedApplicationInboxAggregatesOnlyTheAuthenticatedCreatorsOpportunities() {

        Fixture fixture = createFixture(2);

        OpportunityApplicationResponse firstApplication =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        ResearchOpportunity secondOpportunity = new ResearchOpportunity();
        secondOpportunity.setCreator(fixture.creator());
        secondOpportunity.setCreatorAffiliation(fixture.creatorAffiliation());
        secondOpportunity.setTitle("Second Owner Opportunity for Inbox Testing");
        secondOpportunity.setSummary(
                "A separate recruitment campaign used to verify the aggregate inbox."
        );
        secondOpportunity.setResearchArea("Computer Science");
        secondOpportunity.setProjectStage(OpportunityProjectStage.ANALYSIS);
        secondOpportunity.setConfidentialityLevel(
                OpportunityConfidentialityLevel.STANDARD
        );
        secondOpportunity.setVisibility(OpportunityVisibility.CAMPUS);
        secondOpportunity.setStatus(OpportunityStatus.OPEN);
        secondOpportunity.setPublishedAt(Instant.now());
        secondOpportunity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(secondOpportunity);
        entityManager.flush();

        OpportunityRole secondRole = new OpportunityRole();
        secondRole.setOpportunity(secondOpportunity);
        secondRole.setRoleName("Data Analyst");
        secondRole.setOpeningsTotal(2);
        secondRole.setFilledOpenings(0);
        secondRole.setDisplayOrder(0);
        entityManager.persist(secondRole);
        entityManager.flush();

        OpportunityApplicationResponse secondApplication =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        secondOpportunity.getId(),
                        applicationRequest(fixture.applicantAffiliation(), secondRole)
                );

        var creatorInbox = applicationService.getReceivedApplications(
                fixture.creator().getId(),
                OpportunityApplicationStatus.SUBMITTED,
                0,
                20
        );

        assertEquals(2, creatorInbox.totalElements());
        assertTrue(creatorInbox.content().stream()
                .anyMatch(item -> item.id().equals(firstApplication.id())));
        assertTrue(creatorInbox.content().stream()
                .anyMatch(item -> item.id().equals(secondApplication.id())));

        User unrelatedResearcher = createResearcher(
                "inbox-outsider-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );

        var unrelatedInbox = applicationService.getReceivedApplications(
                unrelatedResearcher.getId(),
                null,
                0,
                20
        );

        assertEquals(0, unrelatedInbox.totalElements());
        assertTrue(unrelatedInbox.content().isEmpty());
    }

    @Test
    void normalizedApplicationStatementMustStillMeetMinimumLength() {

        Fixture fixture = createFixture(2);

        OpportunityApplicationRequest request =
                new OpportunityApplicationRequest(
                        fixture.applicantAffiliation().getId(),
                        fixture.role().getId(),
                        "                              "
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        request
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals(0, applicationRepository.count());
    }


    @Test
    void duplicateApplicationForSameOpportunityIsRejected() {

        Fixture fixture = createFixture(2);
        OpportunityApplicationRequest request =
                applicationRequest(fixture.applicantAffiliation(), fixture.role());

        applicationService.applyToOpportunity(
                fixture.applicant().getId(),
                fixture.opportunity().getId(),
                request
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        request
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(1, applicationRepository.count());
    }

    @Test
    void hiddenOpportunityBlocksNewApplicationsAndAcceptanceOfExistingPendingApplications() {
        Fixture fixture = createFixture(2);
        OpportunityApplicationResponse submitted = applicationService.applyToOpportunity(
                fixture.applicant().getId(), fixture.opportunity().getId(),
                applicationRequest(fixture.applicantAffiliation(), fixture.role())
        );

        fixture.opportunity().setModerationStatus(OpportunityModerationStatus.HIDDEN);
        fixture.opportunity().setModeratedAt(Instant.now());
        fixture.opportunity().setModeratedBy(fixture.admin());
        entityManager.flush();

        ResponseStatusException newApplication = assertThrows(ResponseStatusException.class,
                () -> applicationService.applyToOpportunity(
                        fixture.applicant().getId(), fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                ));
        assertEquals(HttpStatus.CONFLICT, newApplication.getStatusCode());

        ResponseStatusException acceptance = assertThrows(ResponseStatusException.class,
                () -> applicationService.updateApplicationStatus(
                        fixture.creator().getId(), fixture.opportunity().getId(), submitted.id(),
                        new OpportunityApplicationStatusRequest(OpportunityApplicationStatus.ACCEPTED,
                                "Selected after review.")));
        assertEquals(HttpStatus.CONFLICT, acceptance.getStatusCode());
        assertEquals(OpportunityApplicationStatus.SUBMITTED,
                applicationRepository.findById(submitted.id()).orElseThrow().getStatus());
    }

    @Test
    void applicantCanWithdrawBeforeDecisionButCannotReapply() {

        Fixture fixture = createFixture(2);

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        OpportunityApplicationResponse withdrawn =
                applicationService.withdrawApplication(
                        fixture.applicant().getId(),
                        submitted.id()
                );

        assertEquals(OpportunityApplicationStatus.WITHDRAWN, withdrawn.status());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());

        List<Map<String, Object>> auditRows = loadAuditRows(
                "opportunity_application_id", submitted.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("SUBMITTED", auditRows.get(0).get("to_status"));
        assertEquals(fixture.applicant().getId(), auditRows.get(0).get("actor_user_id"));
        assertEquals("SUBMITTED", auditRows.get(1).get("from_status"));
        assertEquals("WITHDRAWN", auditRows.get(1).get("to_status"));
        assertEquals(fixture.applicant().getId(), auditRows.get(1).get("actor_user_id"));
    }

    @Test
    void acceptingApplicationForLinkedDraftProjectCreatesPreviewMembershipUntilProjectActivation() {
        Fixture fixture = createFixture(2);

        ResearchProject project = new ResearchProject();
        project.setOwner(fixture.creator());
        project.setOwnerAffiliation(fixture.creatorAffiliation());
        project.setTitle("Application Recruitment Project");
        project.setResearchGoal("Validate accepted applications become Project collaborators.");
        project.setResearchArea("Speech Recognition");
        project.setProjectStage(ResearchProjectStage.PLANNING);
        project.setStatus(ResearchProjectStatus.DRAFT);
        entityManager.persist(project);
        fixture.opportunity().setResearchProject(project);
        entityManager.flush();

        OpportunityApplicationResponse submitted = applicationService.applyToOpportunity(
                fixture.applicant().getId(), fixture.opportunity().getId(),
                applicationRequest(fixture.applicantAffiliation(), fixture.role())
        );
        ResearcherProfile applicantProfile = entityManager.find(
                ResearcherProfile.class, fixture.applicant().getId());
        applicantProfile.setProfileVisibility(ProfileVisibility.CAMPUS);
        entityManager.flush();
        var pendingDirectInvitation = projectInvitationService.createInvitation(
                fixture.creator().getId(), project.getId(),
                new ResearchProjectInvitationCreateRequest(fixture.applicant().getId(),
                        "Legacy direct invite created after application submission."));
        OpportunityApplicationResponse accepted = applicationService.updateApplicationStatus(
                fixture.creator().getId(), fixture.opportunity().getId(), submitted.id(),
                new OpportunityApplicationStatusRequest(OpportunityApplicationStatus.ACCEPTED, "Selected."));

        assertEquals(OpportunityApplicationStatus.ACCEPTED, accepted.status());
        assertEquals(ResearchProjectInvitationStatus.CANCELLED,
                projectInvitationRepository.findById(pendingDirectInvitation.id()).orElseThrow().getStatus());
        List<Map<String, Object>> directInvitationAudit = loadAuditRows(
                "research_project_invitation_id", pendingDirectInvitation.id());
        assertEquals("CANCELLED", directInvitationAudit.get(directInvitationAudit.size() - 1).get("to_status"));
        assertEquals(1, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.getId(), fixture.applicant().getId(), ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH));
        assertEquals(0, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.getId(), fixture.applicant().getId(), ResearchProjectMembershipStatus.ACTIVE));
        var previewMembership = projectMemberRepository.findCurrentMembershipForUpdate(
                project.getId(), fixture.applicant().getId()).orElseThrow();
        assertEquals(fixture.role().getId(), previewMembership.getOpportunityRole().getId());
        assertEquals(submitted.id(), previewMembership.getApplication().getId());

        var sharedProjects = projectService.listSharedProjects(
                fixture.applicant().getId(), null, null, 0, 20);
        assertEquals(1, sharedProjects.totalElements());
        assertEquals(ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH,
                sharedProjects.content().get(0).membershipStatus());
        assertThrows(ResponseStatusException.class, () ->
                projectService.getMyProject(fixture.applicant().getId(), project.getId()));

        var ownerProject = projectService.getMyProject(fixture.creator().getId(), project.getId());
        projectService.updateProjectStatus(fixture.creator().getId(), project.getId(),
                new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.ACTIVE, ownerProject.version()));

        assertEquals(1, projectMemberRepository.countByProject_IdAndMember_IdAndStatus(
                project.getId(), fixture.applicant().getId(), ResearchProjectMembershipStatus.ACTIVE));
        assertEquals(project.getId(), projectService.getMyProject(
                fixture.applicant().getId(), project.getId()).id());
    }

    @Test
    void removingAcceptedApplicationMemberReleasesCapacityAndAllowsReapplication() {
        Fixture fixture = createFixture(1);

        ResearchProject project = new ResearchProject();
        project.setOwner(fixture.creator());
        project.setOwnerAffiliation(fixture.creatorAffiliation());
        project.setTitle("Reapplication Lifecycle Project");
        project.setResearchGoal("Verify removing an accepted collaborator restores the role opening.");
        project.setResearchArea("Speech Recognition");
        project.setProjectStage(ResearchProjectStage.PLANNING);
        project.setStatus(ResearchProjectStatus.ACTIVE);
        project.setActivatedAt(Instant.now());
        entityManager.persist(project);
        fixture.opportunity().setResearchProject(project);
        entityManager.flush();

        OpportunityApplicationResponse firstApplication = applicationService.applyToOpportunity(
                fixture.applicant().getId(), fixture.opportunity().getId(),
                applicationRequest(fixture.applicantAffiliation(), fixture.role())
        );
        applicationService.updateApplicationStatus(
                fixture.creator().getId(), fixture.opportunity().getId(), firstApplication.id(),
                new OpportunityApplicationStatusRequest(OpportunityApplicationStatus.ACCEPTED, "Selected."));

        var acceptedMember = projectMemberRepository.findCurrentMembershipForUpdate(
                project.getId(), fixture.applicant().getId()).orElseThrow();
        assertEquals(1, roleRepository.findById(fixture.role().getId()).orElseThrow().getFilledOpenings());
        assertEquals(OpportunityStatus.FILLED, opportunityRepository.findById(fixture.opportunity().getId())
                .orElseThrow().getStatus());

        projectInvitationService.removeMember(
                fixture.creator().getId(), project.getId(), acceptedMember.getId());

        assertEquals(OpportunityApplicationStatus.REMOVED, applicationRepository.findById(firstApplication.id())
                .orElseThrow().getStatus());
        assertEquals(0, roleRepository.findById(fixture.role().getId()).orElseThrow().getFilledOpenings());
        assertEquals(OpportunityStatus.OPEN, opportunityRepository.findById(fixture.opportunity().getId())
                .orElseThrow().getStatus());
        assertEquals(ResearchProjectMembershipStatus.REMOVED, projectMemberRepository
                .findById(acceptedMember.getId()).orElseThrow().getStatus());
        List<Map<String, Object>> removalAudit = loadAuditRows(
                "opportunity_application_id", firstApplication.id());
        assertEquals(List.of("SUBMITTED", "ACCEPTED", "REMOVED"), removalAudit.stream()
                .map(row -> (String) row.get("to_status")).toList());

        OpportunityApplicationResponse secondApplication = applicationService.applyToOpportunity(
                fixture.applicant().getId(), fixture.opportunity().getId(),
                applicationRequest(fixture.applicantAffiliation(), fixture.role())
        );
        assertNotEquals(firstApplication.id(), secondApplication.id());
        assertEquals(OpportunityApplicationStatus.SUBMITTED, secondApplication.status());
    }

    @Test
    void acceptingApplicationConsumesRoleCapacityAndFillsOpportunity() {

        Fixture fixture = createFixture(1);

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        OpportunityApplicationStatusRequest acceptRequest =
                new OpportunityApplicationStatusRequest(
                        OpportunityApplicationStatus.ACCEPTED,
                        "Selected for the research role."
                );

        OpportunityApplicationResponse accepted =
                applicationService.updateApplicationStatus(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        submitted.id(),
                        acceptRequest
                );

        assertEquals(OpportunityApplicationStatus.ACCEPTED, accepted.status());
        assertEquals("Selected for the research role.", accepted.decisionNote());
        assertNotNull(accepted.reviewedAt());

        OpportunityRole updatedRole =
                roleRepository.findById(fixture.role().getId()).orElseThrow();

        ResearchOpportunity updatedOpportunity =
                opportunityRepository.findById(fixture.opportunity().getId())
                        .orElseThrow();

        assertEquals(1, updatedRole.getFilledOpenings());
        assertEquals(OpportunityStatus.FILLED, updatedOpportunity.getStatus());

        // Retrying the same accepted transition is idempotent and must not
        // increment the capacity counter a second time.
        applicationService.updateApplicationStatus(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                submitted.id(),
                acceptRequest
        );

        assertEquals(
                1,
                roleRepository.findById(fixture.role().getId())
                        .orElseThrow()
                        .getFilledOpenings()
        );
    }

    @Test
    void aRoleCannotAcceptMoreApplicantsThanItsConfiguredCapacity() {

        Fixture fixture = createFixture(1);

        OpportunityApplicationResponse firstApplication =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        User secondApplicant = createResearcher(
                "second-applicant-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );
        Affiliation secondAffiliation = createVerifiedAffiliation(
                secondApplicant,
                AffiliationType.STUDENT,
                fixture.admin()
        );

        OpportunityApplicationResponse secondApplication =
                applicationService.applyToOpportunity(
                        secondApplicant.getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(secondAffiliation, fixture.role())
                );

        applicationService.updateApplicationStatus(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                firstApplication.id(),
                new OpportunityApplicationStatusRequest(
                        OpportunityApplicationStatus.ACCEPTED,
                        null
                )
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.updateApplicationStatus(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        secondApplication.id(),
                        new OpportunityApplicationStatusRequest(
                                OpportunityApplicationStatus.ACCEPTED,
                                null
                        )
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(
                1,
                roleRepository.findById(fixture.role().getId())
                        .orElseThrow()
                        .getFilledOpenings()
        );
        assertEquals(
                OpportunityApplicationStatus.SUBMITTED,
                applicationRepository.findById(secondApplication.id())
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void creatorCanMoveSubmittedApplicationToReviewAndRejectIt() {

        Fixture fixture = createFixture(2);

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        OpportunityApplicationResponse underReview =
                applicationService.updateApplicationStatus(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        submitted.id(),
                        new OpportunityApplicationStatusRequest(
                                OpportunityApplicationStatus.UNDER_REVIEW,
                                "Reviewing the applicant's research experience."
                        )
                );

        assertEquals(OpportunityApplicationStatus.UNDER_REVIEW, underReview.status());
        assertNotNull(underReview.reviewedAt());

        OpportunityApplicationResponse rejected =
                applicationService.updateApplicationStatus(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        submitted.id(),
                        new OpportunityApplicationStatusRequest(
                                OpportunityApplicationStatus.REJECTED,
                                "The current openings require a different skill set."
                        )
                );

        assertEquals(OpportunityApplicationStatus.REJECTED, rejected.status());
        assertEquals(
                "The current openings require a different skill set.",
                rejected.decisionNote()
        );

        assertEquals(
                1,
                collaborationEmailOutboxRepository.countByEventTypeAndDeliveryStatus(
                        CollaborationEmailEventType.APPLICATION_RECEIVED,
                        NotificationDeliveryStatus.PENDING
                )
        );
        assertEquals(
                2,
                collaborationEmailOutboxRepository.countByEventTypeAndDeliveryStatus(
                        CollaborationEmailEventType.APPLICATION_STATUS_CHANGED,
                        NotificationDeliveryStatus.PENDING
                )
        );

        List<Map<String, Object>> auditRows = loadAuditRows(
                "opportunity_application_id", submitted.id()
        );
        assertEquals(3, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("SUBMITTED", auditRows.get(0).get("to_status"));
        assertEquals(fixture.applicant().getId(), auditRows.get(0).get("actor_user_id"));
        assertEquals("SUBMITTED", auditRows.get(1).get("from_status"));
        assertEquals("UNDER_REVIEW", auditRows.get(1).get("to_status"));
        assertEquals(fixture.creator().getId(), auditRows.get(1).get("actor_user_id"));
        assertEquals("Reviewing the applicant's research experience.", auditRows.get(1).get("note"));
        assertEquals("UNDER_REVIEW", auditRows.get(2).get("from_status"));
        assertEquals("REJECTED", auditRows.get(2).get("to_status"));
        assertEquals(fixture.creator().getId(), auditRows.get(2).get("actor_user_id"));
        assertEquals("The current openings require a different skill set.", auditRows.get(2).get("note"));
    }

    @Test
    void creatorCannotApplyToOwnOpportunity() {

        Fixture fixture = createFixture(2);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.applyToOpportunity(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(
                                fixture.creatorAffiliation(),
                                fixture.role()
                        )
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void pendingApplicantAffiliationCannotSubmitApplication() {

        Fixture fixture = createFixture(2);
        User pendingApplicant = createResearcher(
                "pending-applicant-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );
        Affiliation pendingAffiliation = createPendingAffiliation(pendingApplicant);

        assertThrows(
                AccessDeniedException.class,
                () -> applicationService.applyToOpportunity(
                        pendingApplicant.getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(pendingAffiliation, fixture.role())
                )
        );
    }

    @Test
    void applicantWhoAcquiresAdminRoleCannotBeAccepted() {

        Fixture fixture = createFixture(1);
        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        // A user may have a role change between submitting and being selected.
        grantRole(fixture.applicant(), "ADMIN");

        assertThrows(
                AccessDeniedException.class,
                () -> applicationService.updateApplicationStatus(
                        fixture.creator().getId(),
                        fixture.opportunity().getId(),
                        submitted.id(),
                        new OpportunityApplicationStatusRequest(
                                OpportunityApplicationStatus.ACCEPTED,
                                null
                        )
                )
        );

        assertEquals(
                0,
                roleRepository.findById(fixture.role().getId())
                        .orElseThrow()
                        .getFilledOpenings()
        );
        assertEquals(
                OpportunityApplicationStatus.SUBMITTED,
                applicationRepository.findById(submitted.id())
                        .orElseThrow()
                        .getStatus()
        );
    }


    @Test
    void acceptedApplicationCannotBeWithdrawn() {

        Fixture fixture = createFixture(1);

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(fixture.applicantAffiliation(), fixture.role())
                );

        applicationService.updateApplicationStatus(
                fixture.creator().getId(),
                fixture.opportunity().getId(),
                submitted.id(),
                new OpportunityApplicationStatusRequest(
                        OpportunityApplicationStatus.ACCEPTED,
                        null
                )
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> applicationService.withdrawApplication(
                        fixture.applicant().getId(),
                        submitted.id()
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void nonOwnerCannotReadOrReviewOpportunityApplications() {

        Fixture fixture = createFixture(2);
        User anotherResearcher = createResearcher(
                "another-creator-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );
        Affiliation anotherAffiliation = createVerifiedAffiliation(
                anotherResearcher,
                AffiliationType.STUDENT
        );

        assertThrows(
                ResponseStatusException.class,
                () -> applicationService.getOpportunityApplications(
                        anotherResearcher.getId(),
                        fixture.opportunity().getId(),
                        null,
                        0,
                        20
                )
        );

        // Keep the extra verified affiliation fixture meaningful for the
        // same ownership model used by opportunity creation.
        assertNotNull(anotherAffiliation.getId());

        OpportunityApplicationResponse submitted =
                applicationService.applyToOpportunity(
                        fixture.applicant().getId(),
                        fixture.opportunity().getId(),
                        applicationRequest(
                                fixture.applicantAffiliation(),
                                fixture.role()
                        )
                );

        assertThrows(
                ResponseStatusException.class,
                () -> applicationService.getOpportunityApplication(
                        anotherResearcher.getId(),
                        fixture.opportunity().getId(),
                        submitted.id()
                )
        );

        assertThrows(
                ResponseStatusException.class,
                () -> applicationService.updateApplicationStatus(
                        anotherResearcher.getId(),
                        fixture.opportunity().getId(),
                        submitted.id(),
                        new OpportunityApplicationStatusRequest(
                                OpportunityApplicationStatus.REJECTED,
                                "Unauthorized review must not change this application."
                        )
                )
        );

        assertEquals(
                OpportunityApplicationStatus.SUBMITTED,
                applicationRepository.findById(submitted.id())
                        .orElseThrow()
                        .getStatus()
        );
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

    private Fixture createFixture(int openings) {

        User admin = createAdmin("admin-" + UUID.randomUUID().toString().substring(0, 8));

        User creator = createResearcher(
                "creator-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );

        User applicant = createResearcher(
                "applicant-" + UUID.randomUUID().toString().substring(0, 8),
                "STUDENT",
                AccountStatus.ACTIVE
        );

        Affiliation creatorAffiliation = createVerifiedAffiliation(
                creator,
                AffiliationType.STUDENT,
                admin
        );

        Affiliation applicantAffiliation = createVerifiedAffiliation(
                applicant,
                AffiliationType.STUDENT,
                admin
        );

        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(applicant);
        profile.setDisplayName("Applicant Profile");
        profile.setBiography("This profile is used for application integration tests.");
        profile.setProfileVisibility(ProfileVisibility.PRIVATE);
        entityManager.persist(profile);

        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setCreator(creator);
        opportunity.setCreatorAffiliation(creatorAffiliation);
        opportunity.setTitle("Research Opportunity for Integration Testing");
        opportunity.setSummary(
                "A sufficiently detailed summary of this research opportunity for testing."
        );
        opportunity.setResearchArea("Computer Science");
        opportunity.setProjectStage(OpportunityProjectStage.PLANNING);
        opportunity.setConfidentialityLevel(
                OpportunityConfidentialityLevel.STANDARD
        );
        opportunity.setVisibility(OpportunityVisibility.CAMPUS);
        opportunity.setStatus(OpportunityStatus.OPEN);
        opportunity.setPublishedAt(Instant.now());
        opportunity.setApplicationDeadlineAt(Instant.now().plusSeconds(86_400));
        entityManager.persist(opportunity);
        entityManager.flush();

        OpportunityRole role = new OpportunityRole();
        role.setOpportunity(opportunity);
        role.setRoleName("Research Assistant");
        role.setOpeningsTotal(openings);
        role.setFilledOpenings(0);
        role.setDisplayOrder(0);
        entityManager.persist(role);
        entityManager.flush();

        return new Fixture(
                admin,
                creator,
                applicant,
                creatorAffiliation,
                applicantAffiliation,
                opportunity,
                role
        );
    }

    private User createAdmin(String username) {
        User admin = createUser(username, AccountStatus.ACTIVE);
        grantRole(admin, "ADMIN");
        return admin;
    }

    private User createResearcher(
            String username,
            String roleCode,
            AccountStatus status
    ) {
        User user = createUser(username, status);
        grantRole(user, roleCode);
        return user;
    }

    private User createUser(String username, AccountStatus status) {

        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@opportunity-application.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(status);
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
            AffiliationType affiliationType
    ) {
        User admin = createAdmin(
                "reviewer-" + UUID.randomUUID().toString().substring(0, 8)
        );
        return createVerifiedAffiliation(user, affiliationType, admin);
    }

    private Affiliation createVerifiedAffiliation(
            User user,
            AffiliationType affiliationType,
            User adminReviewer
    ) {

        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(affiliationType);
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
        verificationRecord.setClaimType(
                affiliationType == AffiliationType.STUDENT
                        ? VerificationClaimType.STUDENT_AFFILIATION
                        : VerificationClaimType.FACULTY_AFFILIATION
        );
        verificationRecord.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        verificationRecord.setStatus(VerificationStatus.VERIFIED);
        verificationRecord.setReviewer(adminReviewer);
        verificationRecord.setReviewedAt(Instant.now());
        entityManager.persist(verificationRecord);

        return affiliation;
    }

    private Affiliation createPendingAffiliation(User user) {

        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(AffiliationType.STUDENT);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        affiliation.setCurrent(true);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();
        return affiliation;
    }

    private OpportunityApplicationRequest applicationRequest(
            Affiliation affiliation,
            OpportunityRole role
    ) {
        return new OpportunityApplicationRequest(
                affiliation.getId(),
                role.getId(),
                "I am interested in this research project and can contribute the required skills."
        );
    }

    private record Fixture(
            User admin,
            User creator,
            User applicant,
            Affiliation creatorAffiliation,
            Affiliation applicantAffiliation,
            ResearchOpportunity opportunity,
            OpportunityRole role
    ) {
    }
}
