package com.researchconnect.service.impl;

import com.researchconnect.dto.*;
import com.researchconnect.entity.*;
import com.researchconnect.enums.*;
import com.researchconnect.repository.CollaborationEmailOutboxRepository;
import com.researchconnect.repository.ResearchProjectContributionRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectResponsibilityRepository;
import com.researchconnect.repository.ResearchProjectTaskRepository;
import com.researchconnect.service.ResearchProjectCollaborationService;
import com.researchconnect.service.ResearchProjectInvitationService;
import com.researchconnect.service.ResearchProjectService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResearchProjectCollaborationServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ResearchProjectService projectService;

    @Autowired
    private ResearchProjectInvitationService invitationService;

    @Autowired
    private ResearchProjectCollaborationService collaborationService;

    @Autowired
    private ResearchProjectMemberRepository memberRepository;

    @Autowired
    private ResearchProjectResponsibilityRepository responsibilityRepository;

    @Autowired
    private ResearchProjectTaskRepository taskRepository;

    @Autowired
    private ResearchProjectContributionRepository contributionRepository;

    @Autowired
    private CollaborationEmailOutboxRepository outboxRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();
        assertEquals("researchconnect_test", databaseName,
                "Project collaboration tests must never use a non-test database.");
    }

    @Test
    void responsibilityAndTaskWorkflowsCreateHistoryAndQueueEmails() {
        Fixture fixture = createActiveTeamFixture();

        ProjectResponsibilityResponse responsibility = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Bangla speech dataset collection",
                        "Collect and curate speech samples for the research project.",
                        ProjectResponsibilityCategory.DATA_COLLECTION,
                        fixture.member().getId(),
                        LocalDate.now(ZoneId.of("Asia/Dhaka")).minusDays(1),
                        LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(20)
                )
        );
        assertEquals(ProjectResponsibilityStatus.ASSIGNED, responsibility.status());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_ASSIGNED,
                NotificationDeliveryStatus.PENDING
        ));

        ProjectResponsibilityResponse accepted = collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), responsibility.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.ACCEPTED, "I accept this responsibility." )
        );
        assertEquals(ProjectResponsibilityStatus.ACCEPTED, accepted.status());

        ProjectResponsibilityResponse inProgress = collaborationService.updateResponsibilityStatus(
                fixture.member().getId(), fixture.projectId(), responsibility.id(),
                new ProjectResponsibilityStatusRequest(ProjectResponsibilityStatus.IN_PROGRESS,
                        inProgressVersion(accepted), "Collection has started.")
        );
        assertEquals(ProjectResponsibilityStatus.IN_PROGRESS, inProgress.status());

        ProjectTaskResponse task = collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Collect first ten audio samples",
                        "Collect ten consented Bangla audio samples.",
                        responsibility.id(), null, fixture.member().getId(),
                        ProjectTaskPriority.HIGH,
                        LocalDate.now(ZoneId.of("Asia/Dhaka")), LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(5),
                        "Use approved consent records and anonymize identifiers before dataset publication.",
                        "A validated CSV manifest and a short collection note."
                )
        );
        assertEquals(ProjectTaskStatus.TODO, task.status());
        assertTrue(task.requirements().contains("approved consent"));
        assertTrue(task.deliverables().contains("CSV manifest"));
        assertEquals("Researcher " + fixture.member().getUsername(), task.assigneeDisplayName());

        ProjectTaskResponse started = collaborationService.updateTaskStatus(
                fixture.member().getId(), fixture.projectId(), task.id(),
                new ProjectTaskStatusRequest(ProjectTaskStatus.IN_PROGRESS, null, task.version())
        );
        ProjectTaskResponse blocked = collaborationService.updateTaskStatus(
                fixture.member().getId(), fixture.projectId(), task.id(),
                new ProjectTaskStatusRequest(ProjectTaskStatus.BLOCKED,
                        "Waiting for participant consent confirmation.", started.version())
        );
        assertEquals(ProjectTaskStatus.BLOCKED, blocked.status());
        assertNotNull(blocked.blockedReason());

        ResponseStatusException directCompletion = assertThrows(ResponseStatusException.class, () ->
                collaborationService.updateTaskStatus(
                        fixture.member().getId(), fixture.projectId(), task.id(),
                        new ProjectTaskStatusRequest(ProjectTaskStatus.COMPLETED, null, blocked.version())
                ));
        assertEquals(409, directCompletion.getStatusCode().value(), "An assignee cannot mark a task complete without review.");

        ProjectTaskSubmissionResponse partial = collaborationService.submitTaskProgress(
                fixture.member().getId(), fixture.projectId(), task.id(),
                new ProjectTaskSubmissionCreateRequest(60,
                        "Collected the first six consented Bangla audio samples and documented consent metadata.",
                        "https://example.com/partial-dataset-notes")
        );
        assertEquals(ProjectTaskSubmissionStatus.PENDING, partial.reviewStatus());
        assertEquals(ProjectTaskStatus.IN_REVIEW,
                collaborationService.getTask(fixture.owner().getId(), fixture.projectId(), task.id()).status());
        ProjectTaskSubmissionResponse acknowledged = collaborationService.reviewTaskSubmission(
                fixture.owner().getId(), fixture.projectId(), task.id(), partial.id(),
                new ProjectTaskReviewRequest(ProjectTaskReviewDecision.ACKNOWLEDGE_PROGRESS, "The current progress and consent notes look good."));
        assertEquals(ProjectTaskSubmissionStatus.ACKNOWLEDGED, acknowledged.reviewStatus());
        ProjectTaskResponse inProgressAfterReview = collaborationService.getTask(fixture.owner().getId(), fixture.projectId(), task.id());
        assertEquals(ProjectTaskStatus.IN_PROGRESS, inProgressAfterReview.status());
        assertEquals(60, inProgressAfterReview.progressPercentage());

        ProjectTaskSubmissionResponse submitted = collaborationService.submitTaskProgress(
                fixture.member().getId(), fixture.projectId(), task.id(),
                new ProjectTaskSubmissionCreateRequest(100,
                        "Collected and checked all ten consented Bangla audio samples and recorded the dataset manifest.",
                        "https://example.com/dataset-manifest")
        );
        assertEquals(ProjectTaskSubmissionStatus.PENDING, submitted.reviewStatus());
        assertEquals(ProjectTaskStatus.IN_REVIEW,
                collaborationService.getTask(fixture.owner().getId(), fixture.projectId(), task.id()).status());

        ProjectTaskSubmissionResponse reviewed = collaborationService.reviewTaskSubmission(
                fixture.owner().getId(), fixture.projectId(), task.id(), submitted.id(),
                new ProjectTaskReviewRequest(ProjectTaskReviewDecision.APPROVE, "Verified the deliverables and evidence."));
        assertEquals(ProjectTaskSubmissionStatus.APPROVED, reviewed.reviewStatus());
        assertEquals(2, collaborationService.taskSubmissions(fixture.owner().getId(), fixture.projectId(), task.id()).size());
        ProjectTaskResponse completed = collaborationService.getTask(fixture.owner().getId(), fixture.projectId(), task.id());
        assertEquals(ProjectTaskStatus.COMPLETED, completed.status());
        assertEquals(100, completed.progressPercentage());
        assertNotNull(completed.completedAt());
        assertTrue(collaborationService.taskHistory(
                fixture.owner().getId(), fixture.projectId(), task.id()).size() >= 4);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_TASK_ASSIGNED, NotificationDeliveryStatus.PENDING) >= 1);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_TASK_STATUS_CHANGED, NotificationDeliveryStatus.PENDING) >= 3);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_DECIDED, NotificationDeliveryStatus.PENDING) >= 1);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_STATUS_CHANGED, NotificationDeliveryStatus.PENDING) >= 1);
        assertNotNull(inProgress);
    }

    @Test
    void cancellingTaskClosesAnyPendingReviewSubmission() {
        Fixture fixture = createActiveTeamFixture();
        ProjectTaskResponse task = collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest("Prepare the initial data dictionary", "Document fields used in the pilot dataset.",
                        null, null, fixture.member().getId(), ProjectTaskPriority.MEDIUM, null,
                        LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(5),
                        "Describe each field and allowed values.", "A reviewed Markdown data dictionary."));
        ProjectTaskSubmissionResponse pending = collaborationService.submitTaskProgress(
                fixture.member().getId(), fixture.projectId(), task.id(),
                new ProjectTaskSubmissionCreateRequest(35,
                        "Drafted the first version of the data dictionary and documented six dataset fields.", null));
        ProjectTaskResponse inReview = collaborationService.getTask(fixture.owner().getId(), fixture.projectId(), task.id());

        ProjectTaskResponse cancelled = collaborationService.updateTaskStatus(
                fixture.owner().getId(), fixture.projectId(), task.id(),
                new ProjectTaskStatusRequest(ProjectTaskStatus.CANCELLED, null, inReview.version()));

        assertEquals(ProjectTaskStatus.CANCELLED, cancelled.status());
        ProjectTaskSubmissionResponse closed = collaborationService.taskSubmissions(
                        fixture.owner().getId(), fixture.projectId(), task.id()).stream()
                .filter(item -> item.id().equals(pending.id())).findFirst().orElseThrow();
        assertEquals(ProjectTaskSubmissionStatus.CANCELLED, closed.reviewStatus());
        assertEquals(fixture.owner().getUsername(), closed.reviewedByUsername());
        assertNotNull(closed.reviewedAt());
    }

    @Test
    void designatedSupervisorCanAcknowledgeProgressButAssigneeCannotReviewTheirOwnSubmission() {
        Fixture fixture = createActiveTeamFixture();
        User admin = createUser("admin", "ADMIN");
        User supervisor = createUser("supervisor", "FACULTY");
        createVerifiedAffiliation(supervisor, AffiliationType.FACULTY, admin);
        createProfile(supervisor, ProfileVisibility.PUBLIC);
        var invite = invitationService.createInvitation(fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(supervisor.getId(), "Join as a project supervisor."));
        invitationService.decideInvitation(supervisor.getId(), invite.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED));
        var team = invitationService.getProjectTeam(fixture.owner().getId(), fixture.projectId());
        var supervisorMembership = team.members().stream()
                .filter(member -> member.userId().equals(supervisor.getId())).findFirst().orElseThrow();
        collaborationService.updateProjectMemberTaskReviewRole(fixture.owner().getId(), fixture.projectId(),
                supervisorMembership.id(), TaskReviewRole.SUPERVISOR);

        ProjectTaskResponse task = collaborationService.createTask(fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest("Review the pilot data labels", "Check the consistency of the pilot labels.",
                        null, null, fixture.member().getId(), ProjectTaskPriority.MEDIUM, null,
                        LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(7),
                        "Compare every sample against the agreed annotation rules.", "A reviewed label file with flagged disagreements."));
        ProjectTaskSubmissionResponse submission = collaborationService.submitTaskProgress(fixture.member().getId(),
                fixture.projectId(), task.id(), new ProjectTaskSubmissionCreateRequest(45,
                        "Reviewed the first batch of labels and listed cases needing expert judgement.", null));

        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                collaborationService.reviewTaskSubmission(fixture.member().getId(), fixture.projectId(), task.id(),
                        submission.id(), new ProjectTaskReviewRequest(ProjectTaskReviewDecision.ACKNOWLEDGE_PROGRESS, null)));
        ProjectTaskSubmissionResponse acknowledged = collaborationService.reviewTaskSubmission(supervisor.getId(),
                fixture.projectId(), task.id(), submission.id(),
                new ProjectTaskReviewRequest(ProjectTaskReviewDecision.ACKNOWLEDGE_PROGRESS, "Labels look consistent so far."));
        assertEquals(ProjectTaskSubmissionStatus.ACKNOWLEDGED, acknowledged.reviewStatus());
        assertEquals(ProjectTaskStatus.IN_PROGRESS,
                collaborationService.getTask(supervisor.getId(), fixture.projectId(), task.id()).status());
    }

    @Test
    void contributionSubmissionReviewDisputeAndResolutionAreAuditableAndNotified() {
        Fixture fixture = createActiveTeamFixture();

        ProjectContributionResponse submitted = collaborationService.createContribution(
                fixture.member().getId(), fixture.projectId(),
                new ProjectContributionCreateRequest(
                        ProjectContributionCategory.DATA_COLLECTION,
                        "Collected initial pilot speech samples",
                        "Collected and organized the first pilot batch of consented speech samples.",
                        LocalDate.now(ZoneId.of("Asia/Dhaka")), null, null, null, "internal://pilot-batch-01"
                )
        );
        assertEquals(ProjectContributionStatus.SUBMITTED, submitted.status());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_SUBMITTED,
                NotificationDeliveryStatus.PENDING
        ));

        ProjectContributionResponse updated = collaborationService.updateContribution(
                fixture.member().getId(), fixture.projectId(), submitted.id(),
                new ProjectContributionUpdateRequest(
                        ProjectContributionCategory.DATA_COLLECTION,
                        "Collected initial pilot speech samples",
                        "Collected and organized the first pilot batch of consented speech samples with source references.",
                        LocalDate.now(ZoneId.of("Asia/Dhaka")), null, submitted.version()
                )
        );
        assertEquals(0, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_UPDATED,
                NotificationDeliveryStatus.PENDING
        ), "Routine contribution edits must not send email.");

        assertEquals(1L, entityManager.createQuery(
                "select count(notification) from InAppNotification notification "
                        + "where notification.recipient.id = :recipientId "
                        + "and notification.notificationType = :notificationType",
                Long.class
        )
                .setParameter("recipientId", fixture.owner().getId())
                .setParameter("notificationType", CollaborationEmailEventType.PROJECT_CONTRIBUTION_UPDATED.name())
                .getSingleResult(), "Routine contribution edits must create an in-app notification.");

        ProjectContributionResponse rejected = collaborationService.reviewContribution(
                fixture.owner().getId(), fixture.projectId(), submitted.id(),
                new ProjectContributionReviewRequest(
                        ProjectContributionStatus.REJECTED,
                        "Please provide the source consent reference and collection date range.",
                        updated.version()
                )
        );
        assertEquals(ProjectContributionStatus.REJECTED, rejected.status());

        ProjectContributionResponse disputed = collaborationService.disputeContribution(
                fixture.member().getId(), fixture.projectId(), rejected.id(),
                new ProjectContributionDisputeRequest(
                        "The consent reference is stored in the restricted project evidence folder.",
                        rejected.version()
                )
        );
        assertEquals(ProjectContributionStatus.DISPUTED, disputed.status());

        ProjectContributionResponse resolved = collaborationService.reviewContribution(
                fixture.owner().getId(), fixture.projectId(), disputed.id(),
                new ProjectContributionReviewRequest(
                        ProjectContributionStatus.ACKNOWLEDGED,
                        "Evidence reference verified. Contribution acknowledged.",
                        disputed.version()
                )
        );
        assertEquals(ProjectContributionStatus.ACKNOWLEDGED, resolved.status());
        assertNull(resolved.disputeReason());
        assertTrue(collaborationService.contributionHistory(
                fixture.owner().getId(), fixture.projectId(), submitted.id()).size() >= 4);
        assertEquals(1, contributionRepository.count());
        var summary = collaborationService.contributionSummary(fixture.owner().getId(), fixture.projectId());
        assertEquals(1, summary.size());
        assertEquals(1L, summary.get(0).acknowledged());
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_REVIEWED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTED,
                NotificationDeliveryStatus.PENDING
        ));
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTE_RESOLVED,
                NotificationDeliveryStatus.PENDING
        ));
    }

    @Test
    void workingAgreementVersionsAndMemberAcknowledgementsAreTracked() {
        Fixture fixture = createActiveTeamFixture();

        ProjectWorkingAgreementResponse draftV1 = collaborationService.createAgreementDraft(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectWorkingAgreementDraftRequest(
                        "Research Team Working Agreement",
                        "The team will communicate progress weekly, protect participant privacy, and document all research decisions."
                )
        );
        ProjectWorkingAgreementResponse publishedV1 = collaborationService.publishAgreement(
                fixture.owner().getId(), fixture.projectId(), draftV1.id()
        );
        assertEquals(ProjectWorkingAgreementStatus.PUBLISHED, publishedV1.status());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_AGREEMENT_PUBLISHED,
                NotificationDeliveryStatus.PENDING
        ));

        var pendingDashboardV1 = collaborationService.listAgreementAcknowledgements(
                fixture.owner().getId(), fixture.projectId(), publishedV1.id()
        );
        assertEquals(1, pendingDashboardV1.pending());
        assertNull(pendingDashboardV1.content().get(0).status());

        ProjectWorkingAgreementAcknowledgementResponse changesRequested = collaborationService.acknowledgeAgreement(
                fixture.member().getId(), fixture.projectId(), publishedV1.id(),
                new ProjectWorkingAgreementAcknowledgementRequest(
                        ProjectAgreementAcknowledgementStatus.CHANGES_REQUESTED,
                        "Please clarify the expected response time for urgent research blockers.", null
                )
        );
        assertEquals(ProjectAgreementAcknowledgementStatus.CHANGES_REQUESTED, changesRequested.status());
        var dashboardV1 = collaborationService.listAgreementAcknowledgements(
                fixture.owner().getId(), fixture.projectId(), publishedV1.id()
        );
        assertEquals(1, dashboardV1.totalMembers());
        assertEquals(1, dashboardV1.changesRequested());
        assertEquals(0, dashboardV1.pending());
        assertEquals(fixture.member().getId(), dashboardV1.content().get(0).memberUserId());
        assertEquals(1, collaborationService.agreementAcknowledgementHistory(
                fixture.member().getId(), fixture.projectId(), publishedV1.id()).size());

        ProjectWorkingAgreementResponse draftV2 = collaborationService.createAgreementDraft(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectWorkingAgreementDraftRequest(
                        "Research Team Working Agreement",
                        "The team will communicate progress weekly, protect participant privacy, document research decisions, and report blockers within one working day."
                )
        );
        ProjectWorkingAgreementResponse publishedV2 = collaborationService.publishAgreement(
                fixture.owner().getId(), fixture.projectId(), draftV2.id()
        );
        assertEquals(2, publishedV2.versionNumber());
        assertEquals(ProjectWorkingAgreementStatus.SUPERSEDED,
                collaborationService.listAgreementVersions(
                        fixture.owner().getId(), fixture.projectId()).stream()
                        .filter(a -> a.id().equals(publishedV1.id())).findFirst().orElseThrow().status());

        ProjectWorkingAgreementAcknowledgementResponse acknowledged = collaborationService.acknowledgeAgreement(
                fixture.member().getId(), fixture.projectId(), publishedV2.id(),
                new ProjectWorkingAgreementAcknowledgementRequest(
                        ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED, null, null
                )
        );
        assertEquals(ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED, acknowledged.status());
        var dashboardV2 = collaborationService.listAgreementAcknowledgements(
                fixture.owner().getId(), fixture.projectId(), publishedV2.id()
        );
        assertEquals(1, dashboardV2.acknowledged());
        assertEquals(0, dashboardV2.pending());
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_AGREEMENT_CHANGE_REQUESTED,
                NotificationDeliveryStatus.PENDING
        ));
        assertEquals(2, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_AGREEMENT_PUBLISHED,
                NotificationDeliveryStatus.PENDING
        ));
        assertEquals(1, outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_AGREEMENT_ACKNOWLEDGED,
                NotificationDeliveryStatus.PENDING
        ));
    }

    @Test
    void removingMemberReassignsTheirOpenResponsibilitiesAndTasksToOwnerAndNotifies() {
        Fixture fixture = createActiveTeamFixture();
        ProjectResponsibilityResponse responsibility = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Literature review ownership", "Review the core literature for the study.",
                        ProjectResponsibilityCategory.LITERATURE_REVIEW,
                        fixture.member().getId(), null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(10)
                )
        );
        collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), responsibility.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.ACCEPTED, "I accept.")
        );
        ProjectTaskResponse task = collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Prepare literature matrix", "Prepare the initial literature comparison matrix.",
                        responsibility.id(), null, fixture.member().getId(), ProjectTaskPriority.MEDIUM,
                        null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(5)
                )
        );
        ProjectResponsibilityResponse declinedResponsibility = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Second literature responsibility", "A responsibility declined before removal.",
                        ProjectResponsibilityCategory.LITERATURE_REVIEW,
                        fixture.member().getId(), null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(10)
                )
        );
        collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), declinedResponsibility.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.DECLINED,
                        "Unable to take this work.")
        );

        var team = invitationService.getProjectTeam(fixture.owner().getId(), fixture.projectId());
        var member = team.members().stream().filter(m -> m.userId().equals(fixture.member().getId()))
                .findFirst().orElseThrow();
        invitationService.removeMember(fixture.owner().getId(), fixture.projectId(), member.id());

        ProjectResponsibilityResponse reassignedResponsibility = collaborationService.getResponsibility(
                fixture.owner().getId(), fixture.projectId(), responsibility.id()
        );
        ProjectTaskResponse reassignedTask = collaborationService.getTask(
                fixture.owner().getId(), fixture.projectId(), task.id()
        );
        assertEquals(fixture.owner().getId(), reassignedResponsibility.assigneeUserId());
        assertEquals(fixture.owner().getId(), reassignedTask.assigneeUserId());
        ProjectResponsibilityResponse reassignedDeclined = collaborationService.getResponsibility(
                fixture.owner().getId(), fixture.projectId(), declinedResponsibility.id()
        );
        assertEquals(fixture.owner().getId(), reassignedDeclined.assigneeUserId());
        assertEquals(ProjectResponsibilityStatus.ASSIGNED, reassignedDeclined.status());
        assertTrue(collaborationService.responsibilityHistory(
                fixture.owner().getId(), fixture.projectId(), responsibility.id()).stream()
                .anyMatch(e -> e.eventType() == ProjectResponsibilityEventType.REASSIGNED));
        assertTrue(collaborationService.taskHistory(
                fixture.owner().getId(), fixture.projectId(), task.id()).stream()
                .anyMatch(e -> e.eventType() == ProjectTaskEventType.REASSIGNED));
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_MEMBER_REMOVED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_REASSIGNED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_TASK_REASSIGNED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
    }

    @Test
    void terminalProjectLifecycleCancelsOpenResponsibilitiesAndTasks() {
        Fixture fixture = createActiveTeamFixture();
        ProjectResponsibilityResponse responsibility = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Open methodology responsibility", "Prepare the methodology section.",
                        ProjectResponsibilityCategory.METHODOLOGY,
                        fixture.member().getId(), null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(10)
                )
        );
        collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), responsibility.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.ACCEPTED, "I accept." )
        );
        ProjectTaskResponse task = collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Open methodology task", "Prepare the first methodology outline.",
                        responsibility.id(), null, fixture.member().getId(), ProjectTaskPriority.MEDIUM,
                        null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(5)
                )
        );
        ResearchProjectResponse project = projectService.getMyProject(fixture.owner().getId(), fixture.projectId());
        projectService.updateProjectStatus(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.CANCELLED, project.version())
        );
        assertEquals(ProjectResponsibilityStatus.CANCELLED,
                responsibilityRepository.findById(responsibility.id()).orElseThrow().getStatus());
        assertEquals(ProjectTaskStatus.CANCELLED,
                taskRepository.findById(task.id()).orElseThrow().getStatus());
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_CANCELLED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_TASK_CANCELLED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
    }



    @Test
    void responsibilityCannotCompleteWhileTasksRemainOpenAndCancellationClosesTasks() {
        Fixture fixture = createActiveTeamFixture();
        ProjectResponsibilityResponse created = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Literature synthesis", "Synthesize the selected literature.",
                        ProjectResponsibilityCategory.LITERATURE_REVIEW,
                        fixture.member().getId(), null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(10)
                )
        );
        ProjectResponsibilityResponse accepted = collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), created.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.ACCEPTED, "Accepted." )
        );
        ProjectTaskResponse child = collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Prepare literature synthesis notes", "Create a structured synthesis document.",
                        created.id(), null, fixture.member().getId(), ProjectTaskPriority.MEDIUM,
                        null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(5)
                )
        );

        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> collaborationService.updateResponsibilityStatus(
                        fixture.member().getId(), fixture.projectId(), created.id(),
                        new ProjectResponsibilityStatusRequest(ProjectResponsibilityStatus.COMPLETED,
                                accepted.version(), "Attempt completion before the child Task is done.")
                ));

        ProjectResponsibilityResponse cancelled = collaborationService.cancelResponsibility(
                fixture.owner().getId(), fixture.projectId(), created.id()
        );
        assertEquals(ProjectResponsibilityStatus.CANCELLED, cancelled.status());
        assertEquals(ProjectTaskStatus.CANCELLED,
                taskRepository.findById(child.id()).orElseThrow().getStatus());
        assertTrue(outboxRepository.countByEventTypeAndDeliveryStatus(
                CollaborationEmailEventType.PROJECT_TASK_CANCELLED,
                NotificationDeliveryStatus.PENDING
        ) >= 1);
    }

    @Test
    void tasksCannotBeLinkedToDeclinedResponsibilitiesOrTerminalMilestones() {
        Fixture fixture = createActiveTeamFixture();
        ProjectResponsibilityResponse declinedResponsibility = collaborationService.createResponsibility(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectResponsibilityCreateRequest(
                        "Declined literature responsibility",
                        "This responsibility is intentionally declined for validation coverage.",
                        ProjectResponsibilityCategory.LITERATURE_REVIEW,
                        fixture.member().getId(), null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(10)
                )
        );
        collaborationService.decideResponsibility(
                fixture.member().getId(), fixture.projectId(), declinedResponsibility.id(),
                new ProjectResponsibilityDecisionRequest(ProjectResponsibilityStatus.DECLINED,
                        "I cannot take this responsibility.")
        );

        assertThrows(ResponseStatusException.class, () -> collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Task under declined responsibility", "This task must not be created.",
                        declinedResponsibility.id(), null, fixture.member().getId(),
                        ProjectTaskPriority.MEDIUM, null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(3)
                )
        ));

        ProjectMilestoneResponse milestone = projectService.createMilestone(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectMilestoneCreateRequest(
                        "Cancelled milestone", "A terminal milestone used by this validation test.",
                        LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(4), 0
                )
        );
        ProjectMilestoneResponse cancelledMilestone = projectService.updateMilestone(
                fixture.owner().getId(), fixture.projectId(), milestone.id(),
                new ProjectMilestoneUpdateRequest(
                        milestone.title(), milestone.description(), milestone.dueDate(),
                        ProjectMilestoneStatus.CANCELLED, milestone.displayOrder(), milestone.version()
                )
        );
        assertEquals(ProjectMilestoneStatus.CANCELLED, cancelledMilestone.status());

        assertThrows(ResponseStatusException.class, () -> collaborationService.createTask(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectTaskCreateRequest(
                        "Task under cancelled milestone", "This task must not be created.",
                        null, cancelledMilestone.id(), fixture.member().getId(),
                        ProjectTaskPriority.MEDIUM, null, LocalDate.now(ZoneId.of("Asia/Dhaka")).plusDays(3)
                )
        ));
    }

    @Test
    void administratorRoleCannotUseCollaborationServicesEvenWhenCombinedWithResearcherRole() {
        Fixture fixture = createActiveTeamFixture();
        Role adminRole = entityManager.find(Role.class, "ADMIN");
        UserRole additionalAdminRole = new UserRole();
        additionalAdminRole.setId(new UserRoleId(fixture.member().getId(), "ADMIN"));
        additionalAdminRole.setUser(fixture.member());
        additionalAdminRole.setRole(adminRole);
        entityManager.persist(additionalAdminRole);
        entityManager.flush();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> collaborationService.listTasks(
                        fixture.member().getId(), fixture.projectId(), null, null, null, null, null, 0, 20
                ));
    }

    @Test
    void ownerCannotAcknowledgeTheirOwnWorkingAgreement() {
        Fixture fixture = createActiveTeamFixture();
        ProjectWorkingAgreementResponse draft = collaborationService.createAgreementDraft(
                fixture.owner().getId(), fixture.projectId(),
                new ProjectWorkingAgreementDraftRequest(
                        "Research Team Agreement",
                        "The team will respect research integrity and communicate important project updates."
                )
        );
        ProjectWorkingAgreementResponse published = collaborationService.publishAgreement(
                fixture.owner().getId(), fixture.projectId(), draft.id()
        );
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> collaborationService.acknowledgeAgreement(
                        fixture.owner().getId(), fixture.projectId(), published.id(),
                        new ProjectWorkingAgreementAcknowledgementRequest(
                                ProjectAgreementAcknowledgementStatus.ACKNOWLEDGED, null, null
                        )
                ));
    }

    private long inProgressVersion(ProjectResponsibilityResponse accepted) {
        return accepted.version();
    }

    private Fixture createActiveTeamFixture() {
        User admin = createUser("admin", "ADMIN");
        User owner = createUser("owner", "STUDENT");
        User member = createUser("member", "FACULTY");
        Affiliation ownerAffiliation = createVerifiedAffiliation(owner, AffiliationType.STUDENT, admin);
        createVerifiedAffiliation(member, AffiliationType.FACULTY, admin);
        createProfile(owner, ProfileVisibility.PRIVATE);
        createProfile(member, ProfileVisibility.PUBLIC);
        ResearchProjectResponse project = projectService.createProject(owner.getId(),
                new ResearchProjectCreateRequest(
                        ownerAffiliation.getId(), null,
                        "Bangla Voice Research Collaboration", "A test project for team collaboration modules.",
                        "NLP and ASR", ResearchProjectStage.IDEA,
                        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)
                ));
        var invitation = invitationService.createInvitation(owner.getId(), project.id(),
                new ResearchProjectInvitationCreateRequest(member.getId(), "Join the project team."));
        invitationService.decideInvitation(member.getId(), invitation.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED));
        projectService.updateProjectStatus(owner.getId(), project.id(),
                new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.ACTIVE, project.version()));
        return new Fixture(owner, member, ownerAffiliation, project.id());
    }

    private User createUser(String prefix, String roleCode) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = new User();
        user.setUsername("it" + suffix);
        user.setEmail(prefix + suffix + "@project-collaboration.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role);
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
        affiliation.setProgramName("CSE");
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
                ? VerificationClaimType.STUDENT_AFFILIATION
                : VerificationClaimType.FACULTY_AFFILIATION);
        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(VerificationStatus.VERIFIED);
        record.setReviewer(admin);
        record.setReviewedAt(Instant.now());
        entityManager.persist(record);
        entityManager.flush();
        return affiliation;
    }

    private void createProfile(User user, ProfileVisibility visibility) {
        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(user);
        profile.setDisplayName("Researcher " + user.getUsername());
        profile.setBiography("Profile for Project collaboration integration testing.");
        profile.setProfileVisibility(visibility);
        entityManager.persist(profile);
        entityManager.flush();
    }

    private record Fixture(User owner, User member, Affiliation ownerAffiliation, UUID projectId) {}
}
