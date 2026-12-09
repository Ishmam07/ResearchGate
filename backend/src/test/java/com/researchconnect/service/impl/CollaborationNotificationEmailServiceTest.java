package com.researchconnect.service.impl;

import com.researchconnect.enums.CollaborationEmailEventType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class CollaborationNotificationEmailServiceTest {

    @Test
    void applicationStatusEmailNamesTheNewStatusAndOpportunity() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService = new NotificationEmailServiceImpl(
                provider,
                "no-reply@researchconnect.test"
        );

        UUID opportunityId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        emailService.sendCollaborationEventEmail(
                CollaborationEmailEventType.APPLICATION_STATUS_CHANGED,
                "applicant@diu.edu.bd",
                "applicant_23",
                "creator_44",
                "Privacy Preserving Voice Assistant",
                "Machine Learning Researcher",
                "UNDER_REVIEW",
                opportunityId,
                applicationId,
                null
        );

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();

        assertEquals("applicant@diu.edu.bd", message.getTo()[0]);
        assertTrue(message.getSubject().contains("UNDER REVIEW"));
        assertTrue(message.getText().contains("New application status: UNDER REVIEW"));
        assertTrue(message.getText().contains("Privacy Preserving Voice Assistant"));
        assertTrue(message.getText().contains(applicationId.toString()));
    }

    @Test
    void invitationEmailTellsInviteeToOpenFullOpportunityAndRespond() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService = new NotificationEmailServiceImpl(
                provider,
                "no-reply@researchconnect.test"
        );

        UUID opportunityId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        emailService.sendCollaborationEventEmail(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_RECEIVED,
                "invitee@diu.edu.bd",
                "invitee_12",
                "creator_88",
                "Bengali-English Speech Recognition",
                "Dataset Research Assistant",
                null,
                opportunityId,
                null,
                invitationId
        );

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();

        assertEquals("invitee@diu.edu.bd", message.getTo()[0]);
        assertTrue(message.getSubject().contains("invited"));
        assertTrue(message.getText().contains("review the full opportunity details"));
        assertTrue(message.getText().contains("accept or reject"));
        assertTrue(message.getText().contains(invitationId.toString()));
    }

    @Test
    void projectInvitationReceivedEmailLinksToProjectInvitationInbox() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService = new NotificationEmailServiceImpl(
                provider,
                "no-reply@researchconnect.test"
        );

        UUID projectId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        emailService.sendProjectInvitationEmail(
                CollaborationEmailEventType.PROJECT_INVITATION_RECEIVED,
                "invitee@diu.edu.bd",
                "invitee_12",
                "owner_88",
                "Dialect-Aware Bangla Voice Assistant",
                null,
                projectId,
                invitationId
        );

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();

        assertEquals("invitee@diu.edu.bd", message.getTo()[0]);
        assertTrue(message.getSubject().contains("Project team invitation"));
        assertTrue(message.getText().contains("Dialect-Aware Bangla Voice Assistant"));
        assertTrue(message.getText().contains("accept or reject the invitation"));
        assertTrue(message.getText().contains(invitationId.toString()));
    }

    @Test
    void projectInvitationDecisionEmailNotifiesProjectOwner() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService = new NotificationEmailServiceImpl(
                provider,
                "no-reply@researchconnect.test"
        );

        UUID projectId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        emailService.sendProjectInvitationEmail(
                CollaborationEmailEventType.PROJECT_INVITATION_DECIDED,
                "owner@diu.edu.bd",
                "owner_88",
                "invitee_12",
                "Dialect-Aware Bangla Voice Assistant",
                "ACCEPTED",
                projectId,
                invitationId
        );

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();

        assertEquals("owner@diu.edu.bd", message.getTo()[0]);
        assertTrue(message.getSubject().contains("accepted"));
        assertTrue(message.getText().contains("Decision: ACCEPTED"));
        assertTrue(message.getText().contains("view the Project team"));
        assertTrue(message.getText().contains(invitationId.toString()));
    }

    @Test
    void invitationDecisionEmailNotifiesTheOpportunityCreator() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService = new NotificationEmailServiceImpl(
                provider,
                "no-reply@researchconnect.test"
        );

        UUID opportunityId = UUID.randomUUID();
        UUID invitationId = UUID.randomUUID();
        emailService.sendCollaborationEventEmail(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_DECIDED,
                "creator@diu.edu.bd",
                "creator_88",
                "invitee_12",
                "Bengali-English Speech Recognition",
                "Dataset Research Assistant",
                "REJECTED",
                opportunityId,
                null,
                invitationId
        );

        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();

        assertEquals("creator@diu.edu.bd", message.getTo()[0]);
        assertTrue(message.getSubject().contains("rejected"));
        assertTrue(message.getText().contains("invitee_12 responded"));
        assertTrue(message.getText().contains("Invitation decision: REJECTED"));
        assertTrue(message.getText().contains(invitationId.toString()));
    }

}
