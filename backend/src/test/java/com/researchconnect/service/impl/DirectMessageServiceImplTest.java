package com.researchconnect.service.impl;

import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.entity.DirectMessage;
import com.researchconnect.entity.DirectMessageConversation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.repository.DirectMessageConversationRepository;
import com.researchconnect.repository.DirectMessageRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.events.DirectMessageSentEvent;
import com.researchconnect.service.InAppNotificationService;
import org.springframework.context.ApplicationEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DirectMessageServiceImplTest {

    @Mock private DirectMessageConversationRepository conversationRepository;
    @Mock private DirectMessageRepository messageRepository;
    @Mock private OpportunityApplicationRepository applicationRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private AffiliationRepository affiliationRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private InAppNotificationService inAppNotificationService;
    @InjectMocks private DirectMessageServiceImpl service;

    @Test
    void onlyAcceptedApplicantOrOwnerCanStartConversation() {
        UUID applicantId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UUID strangerId = UUID.randomUUID();
        User applicant = new User(); applicant.setId(applicantId);
        User owner = new User(); owner.setId(ownerId);
        ResearchOpportunity opportunity = new ResearchOpportunity(); opportunity.setCreator(owner);
        OpportunityApplication application = new OpportunityApplication();
        application.setId(applicationId); application.setApplicant(applicant);
        application.setOpportunity(opportunity); application.setStatus(OpportunityApplicationStatus.ACCEPTED);
        User active = new User(); active.setId(strangerId); active.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepository.findByIdAndAccountStatusForUpdate(strangerId, AccountStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(userRoleRepository.existsByUser_IdAndRole_Code(strangerId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(strangerId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(strangerId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(true);
        when(applicationRepository.findByIdForUpdate(applicationId)).thenReturn(Optional.of(application));

        assertThrows(ResponseStatusException.class, () -> service.startConversation(strangerId, applicationId));
        verify(conversationRepository, never()).saveAndFlush(any(DirectMessageConversation.class));
    }

    @Test
    void messagingIsBlockedUntilApplicationAccepted() {
        UUID applicantId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        User applicant = new User(); applicant.setId(applicantId);
        User owner = new User(); owner.setId(UUID.randomUUID());
        ResearchOpportunity opportunity = new ResearchOpportunity(); opportunity.setCreator(owner);
        OpportunityApplication application = new OpportunityApplication();
        application.setId(applicationId); application.setApplicant(applicant);
        application.setOpportunity(opportunity); application.setStatus(OpportunityApplicationStatus.SUBMITTED);
        when(userRepository.findByIdAndAccountStatusForUpdate(applicantId, AccountStatus.ACTIVE)).thenReturn(Optional.of(applicant));
        when(userRoleRepository.existsByUser_IdAndRole_Code(applicantId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(applicantId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(applicantId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(true);
        when(applicationRepository.findByIdForUpdate(applicationId)).thenReturn(Optional.of(application));

        assertThrows(ResponseStatusException.class, () -> service.startConversation(applicantId, applicationId));
        verify(conversationRepository, never()).saveAndFlush(any(DirectMessageConversation.class));
    }


    @Test
    void administratorCannotUseMessagingEvenWhenAlsoGrantedStudentRole() {
        UUID userId = UUID.randomUUID();
        User active = new User(); active.setId(userId); active.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.startConversation(userId, UUID.randomUUID()));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(applicationRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void currentVerifiedDiuAffiliationIsRequiredForMessaging() {
        UUID userId = UUID.randomUUID();
        User active = new User(); active.setId(userId); active.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE)).thenReturn(Optional.of(active));
        when(userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(userId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.startConversation(userId, UUID.randomUUID()));

        assertEquals(org.springframework.http.HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(applicationRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void nonParticipantCannotReadConversationHistory() {
        UUID userId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        User active = new User(); active.setId(userId); active.setAccountStatus(AccountStatus.ACTIVE);
        when(userRepository.findById(userId)).thenReturn(Optional.of(active));
        when(userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(userId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(true);
        when(conversationRepository.findParticipantConversation(conversationId, userId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.getMessages(userId, conversationId, 0, 50));

        assertEquals(org.springframework.http.HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(messageRepository, never()).findByConversation_IdOrderByCreatedAtAscIdAsc(any(), any());
    }

    @Test
    void sendingMessageCreatesPersistentRecordAndRecipientNotification() {
        UUID senderId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        User sender = new User(); sender.setId(senderId); sender.setUsername("student");
        User recipient = new User(); recipient.setId(recipientId); recipient.setUsername("owner");
        recipient.setAccountStatus(AccountStatus.ACTIVE);
        DirectMessageConversation conversation = new DirectMessageConversation();
        conversation.setId(conversationId); conversation.setApplicant(sender); conversation.setOwner(recipient);
        OpportunityApplication application = new OpportunityApplication(); application.setStatus(OpportunityApplicationStatus.ACCEPTED);
        conversation.setApplication(application);
        when(userRepository.findByIdAndAccountStatusForUpdate(senderId, AccountStatus.ACTIVE)).thenReturn(Optional.of(sender));
        when(userRoleRepository.existsByUser_IdAndRole_Code(senderId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(senderId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(senderId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(true);
        when(userRepository.findById(recipientId)).thenReturn(Optional.of(recipient));
        when(userRoleRepository.existsByUser_IdAndRole_Code(recipientId, "ADMIN")).thenReturn(false);
        when(userRoleRepository.existsByUser_IdAndRole_Code(recipientId, "STUDENT")).thenReturn(true);
        when(affiliationRepository.existsCurrentVerifiedAffiliation(recipientId, "DIU", AffiliationVerificationStatus.VERIFIED)).thenReturn(true);
        when(conversationRepository.findParticipantConversationForUpdate(conversationId, senderId)).thenReturn(Optional.of(conversation));
        when(userRepository.getReferenceById(senderId)).thenReturn(sender);
        when(messageRepository.saveAndFlush(any(DirectMessage.class))).thenAnswer(invocation -> {
            DirectMessage message = invocation.getArgument(0); message.setId(UUID.randomUUID()); return message;
        });
        when(messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(conversationId, recipientId)).thenReturn(1L);

        var result = service.sendMessage(senderId, conversationId, new SendDirectMessageRequest("  Hello owner  "));

        assertEquals("Hello owner", result.message().content());
        assertEquals(1L, result.unreadCount());
        assertEquals("owner", result.otherParticipantUsername());
        assertEquals(0L, result.senderUnreadCount());
        verify(inAppNotificationService).createNotification(
                eq(recipient), eq(sender), eq("NEW_MESSAGE"),
                eq("New message from student"), eq("student sent you a new message."),
                eq("MESSAGE_CONVERSATION"), eq(conversationId));
        verify(eventPublisher).publishEvent(org.mockito.ArgumentMatchers.argThat((Object event) ->
                event instanceof DirectMessageSentEvent sent
                        && sent.recipientUserId().equals(recipientId)
                        && sent.senderUserId().equals(senderId)
                        && sent.conversationId().equals(conversationId)
                        && sent.preview().equals("Hello owner")));
    }
}
