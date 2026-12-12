package com.researchconnect.service.impl;

import com.researchconnect.entity.CollaborationEmailOutbox;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.CollaborationEmailEventType;
import com.researchconnect.repository.CollaborationEmailOutboxRepository;
import com.researchconnect.service.InAppNotificationService;
import com.researchconnect.service.NotificationEmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CollaborationInAppDeliveryTest {

    private CollaborationEmailOutboxRepository outboxRepository;
    private InAppNotificationService inAppNotificationService;
    private CollaborationEmailNotificationServiceImpl service;
    private User recipient;
    private User actor;
    private ResearchProject project;

    @BeforeEach
    void setUp() {
        outboxRepository = mock(CollaborationEmailOutboxRepository.class);
        inAppNotificationService = mock(InAppNotificationService.class);
        service = new CollaborationEmailNotificationServiceImpl(
                outboxRepository,
                mock(NotificationEmailService.class),
                Clock.fixed(Instant.parse("2026-12-12T00:00:00Z"), ZoneOffset.UTC),
                inAppNotificationService
        );
        recipient = user("recipient_07");
        actor = user("project_owner");
        project = new ResearchProject();
        project.setId(UUID.randomUUID());
        project.setTitle("Bangla Research Collaboration");
    }

    @Test
    void majorAssignmentCreatesInAppAndEmailOutboxRecords() {
        UUID taskId = UUID.randomUUID();

        service.queueProjectUpdate(
                CollaborationEmailEventType.PROJECT_TASK_ASSIGNED,
                recipient, actor, project, "TASK", taskId, "Prepare dataset",
                "ASSIGNED", "A new task was assigned to you."
        );

        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(actor), eq("PROJECT_TASK_ASSIGNED"),
                eq("Project update: task assigned"), any(), eq("TASK"), eq(taskId)
        );
        ArgumentCaptor<CollaborationEmailOutbox> captor =
                ArgumentCaptor.forClass(CollaborationEmailOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(CollaborationEmailEventType.PROJECT_TASK_ASSIGNED, captor.getValue().getEventType());
        assertEquals(recipient.getId(), captor.getValue().getRecipientUserId());
        assertEquals("Prepare dataset", captor.getValue().getRelatedRecordTitle());
    }

    @Test
    void routineTaskEditCreatesOnlyAnInAppNotification() {
        UUID taskId = UUID.randomUUID();

        service.queueProjectUpdate(
                CollaborationEmailEventType.PROJECT_TASK_UPDATED,
                recipient, actor, project, "TASK", taskId, "Prepare dataset",
                "UPDATED", "The task description was refined."
        );

        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(actor), eq("PROJECT_TASK_UPDATED"),
                eq("Project update: task updated"), any(), eq("TASK"), eq(taskId)
        );
        verify(outboxRepository, never()).save(any(CollaborationEmailOutbox.class));
    }

    @Test
    void submittedOpportunityApplicationCreatesInAppAndEmailOutboxRecords() {
        UUID opportunityId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setId(opportunityId);
        opportunity.setTitle("Bangla NLP Collaboration");
        opportunity.setCreator(recipient);
        OpportunityRole role = new OpportunityRole();
        role.setRoleName("Research Assistant");
        OpportunityApplication application = new OpportunityApplication();
        application.setId(applicationId);
        application.setOpportunity(opportunity);
        application.setOpportunityRole(role);
        application.setApplicant(actor);

        service.queueApplicationSubmitted(application);

        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(actor), eq("APPLICATION_SUBMITTED"),
                eq("New opportunity application"), any(), eq("APPLICATION"), eq(applicationId)
        );
        ArgumentCaptor<CollaborationEmailOutbox> captor =
                ArgumentCaptor.forClass(CollaborationEmailOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(CollaborationEmailEventType.APPLICATION_RECEIVED, captor.getValue().getEventType());
        assertEquals(applicationId, captor.getValue().getApplicationId());
    }

    @Test
    void opportunityInvitationReceivedCreatesInAppAndEmailOutboxRecords() {
        UUID opportunityId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        ResearchOpportunity opportunity = new ResearchOpportunity();
        opportunity.setId(opportunityId);
        opportunity.setTitle("Bangla Speech Research");
        OpportunityRole role = new OpportunityRole();
        role.setRoleName("Dataset Researcher");
        OpportunityInvitation invitation = new OpportunityInvitation();
        invitation.setId(invitationId);
        invitation.setOpportunity(opportunity);
        invitation.setOpportunityRole(role);
        invitation.setInviter(actor);
        invitation.setInvitee(recipient);

        service.queueInvitationReceived(invitation);

        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(actor), eq("OPPORTUNITY_INVITATION_RECEIVED"),
                eq("You have a research opportunity invitation"), any(),
                eq("OPPORTUNITY_INVITATION"), eq(invitationId)
        );
        ArgumentCaptor<CollaborationEmailOutbox> captor =
                ArgumentCaptor.forClass(CollaborationEmailOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(CollaborationEmailEventType.OPPORTUNITY_INVITATION_RECEIVED, captor.getValue().getEventType());
        assertEquals(invitationId, captor.getValue().getInvitationId());
    }

    @Test
    void directProjectInvitationCreatesInAppAndEmailOutboxRecords() {
        UUID invitationId = UUID.randomUUID();
        ResearchProjectInvitation invitation = new ResearchProjectInvitation();
        invitation.setId(invitationId);
        invitation.setProject(project);
        invitation.setInviter(actor);
        invitation.setInvitee(recipient);

        service.queueProjectInvitationReceived(invitation);

        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(actor), eq("PROJECT_INVITATION_RECEIVED"),
                eq("Project team invitation received"), any(),
                eq("PROJECT_INVITATION"), eq(invitationId)
        );
        ArgumentCaptor<CollaborationEmailOutbox> captor =
                ArgumentCaptor.forClass(CollaborationEmailOutbox.class);
        verify(outboxRepository).save(captor.capture());
        assertEquals(CollaborationEmailEventType.PROJECT_INVITATION_RECEIVED, captor.getValue().getEventType());
        assertEquals(invitationId, captor.getValue().getInvitationId());
    }

    @Test
    void aNewEventDefaultsToEmailAndInAppUnlessExplicitlyClassifiedAsRoutine() {
        assertTrue(CollaborationEmailEventType.PROJECT_MEMBER_REMOVED.requiresEmail());
        assertTrue(CollaborationEmailEventType.PROJECT_AGREEMENT_PUBLISHED.requiresEmail());
    }

    private User user(String username) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        user.setEmail(username + "@diu.edu.bd");
        user.setAccountStatus(AccountStatus.ACTIVE);
        return user;
    }
}
