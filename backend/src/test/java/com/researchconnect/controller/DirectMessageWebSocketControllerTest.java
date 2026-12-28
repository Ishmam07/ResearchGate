package com.researchconnect.controller;

import com.researchconnect.dto.DirectMessageConversationResponse;
import com.researchconnect.dto.DirectMessageRealtimeEvent;
import com.researchconnect.dto.DirectMessageResponse;
import com.researchconnect.dto.DirectMessageWebSocketSendRequest;
import com.researchconnect.dto.DirectMessageTypingEvent;
import com.researchconnect.dto.DirectMessageReadReceiptEvent;
import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.DirectMessageService;
import com.researchconnect.service.impl.DirectMessagePresenceRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class DirectMessageWebSocketControllerTest {

    @Test
    void persistedMessageIsPublishedToBothConversationParticipantsWithViewerSpecificOwnership() {
        DirectMessageService service = mock(DirectMessageService.class);
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        DirectMessagePresenceRegistry presence = mock(DirectMessagePresenceRegistry.class);
        DirectMessageWebSocketController controller = new DirectMessageWebSocketController(service, messaging, presence);

        UUID senderId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        ResearchConnectUserDetails details = new ResearchConnectUserDetails(senderId, "sender", "encoded", 1,
                List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), true, true);
        var authentication = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
        Instant sentAt = Instant.now();
        DirectMessageResponse saved = new DirectMessageResponse(
                UUID.randomUUID(), conversationId, senderId, "sender", "Hello live", sentAt, null, true);

        when(service.sendMessage(eq(senderId), eq(conversationId), any(SendDirectMessageRequest.class)))
                .thenReturn(new DirectMessageService.DirectMessageResponseWithConversation(saved, 1, "recipient", 0));

        UUID clientMessageId = UUID.randomUUID();
        controller.sendMessage(conversationId, new DirectMessageWebSocketSendRequest(clientMessageId, "Hello live"), authentication);

        ArgumentCaptor<DirectMessageRealtimeEvent> senderEvent = ArgumentCaptor.forClass(DirectMessageRealtimeEvent.class);
        ArgumentCaptor<DirectMessageRealtimeEvent> recipientEvent = ArgumentCaptor.forClass(DirectMessageRealtimeEvent.class);
        verify(messaging).convertAndSendToUser(eq("sender"), eq("/queue/messages"), senderEvent.capture());
        verify(messaging).convertAndSendToUser(eq("recipient"), eq("/queue/messages"), recipientEvent.capture());
        assertEquals(clientMessageId, senderEvent.getValue().clientMessageId());
        assertNull(recipientEvent.getValue().clientMessageId());
        assertEquals(1, recipientEvent.getValue().unreadCount());
    }

    @Test
    void typingEventsAreSentOnlyToTheOtherConversationParticipant() {
        DirectMessageService service = mock(DirectMessageService.class);
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        DirectMessagePresenceRegistry presence = mock(DirectMessagePresenceRegistry.class);
        DirectMessageWebSocketController controller = new DirectMessageWebSocketController(service, messaging, presence);
        UUID senderId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        ResearchConnectUserDetails details = new ResearchConnectUserDetails(senderId, "sender", "encoded", 1,
                List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), true, true);
        var authentication = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
        when(service.getConversation(senderId, conversationId)).thenReturn(conversation(
                conversationId, recipientId, "recipient", 0));

        controller.typing(conversationId, new DirectMessageWebSocketController.TypingStateRequest(true), authentication);

        ArgumentCaptor<DirectMessageTypingEvent> event = ArgumentCaptor.forClass(DirectMessageTypingEvent.class);
        verify(service).assertMessagingEligible(recipientId);
        verify(messaging).convertAndSendToUser(eq("recipient"), eq("/queue/typing"), event.capture());
        assertEquals(conversationId, event.getValue().conversationId());
        assertEquals("sender", event.getValue().username());
        assertTrue(event.getValue().typing());
        verify(messaging, never()).convertAndSendToUser(eq("sender"), eq("/queue/typing"), any());
    }

    @Test
    void readEventsMarkTheConversationAndNotifyBothParticipants() {
        DirectMessageService service = mock(DirectMessageService.class);
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        DirectMessagePresenceRegistry presence = mock(DirectMessagePresenceRegistry.class);
        DirectMessageWebSocketController controller = new DirectMessageWebSocketController(service, messaging, presence);
        UUID readerId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        ResearchConnectUserDetails details = new ResearchConnectUserDetails(readerId, "reader", "encoded", 1,
                List.of(new SimpleGrantedAuthority("ROLE_FACULTY")), true, true);
        var authentication = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
        when(service.getConversation(readerId, conversationId)).thenReturn(conversation(
                conversationId, peerId, "peer", 0));

        controller.markRead(conversationId, authentication);

        verify(service).assertMessagingEligible(peerId);
        verify(service).markConversationRead(readerId, conversationId);
        ArgumentCaptor<DirectMessageReadReceiptEvent> event = ArgumentCaptor.forClass(DirectMessageReadReceiptEvent.class);
        verify(messaging).convertAndSendToUser(eq("peer"), eq("/queue/read-receipts"), event.capture());
        verify(messaging).convertAndSendToUser(eq("reader"), eq("/queue/read-receipts"), any(DirectMessageReadReceiptEvent.class));
        assertEquals(conversationId, event.getValue().conversationId());
        assertEquals(readerId, event.getValue().readerUserId());
    }

    @Test
    void presenceSyncChecksTheResearcherConversationAccessBeforePublishingSnapshots() {
        DirectMessageService service = mock(DirectMessageService.class);
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        DirectMessagePresenceRegistry presence = mock(DirectMessagePresenceRegistry.class);
        DirectMessageWebSocketController controller = new DirectMessageWebSocketController(service, messaging, presence);
        UUID userId = UUID.randomUUID();
        ResearchConnectUserDetails details = new ResearchConnectUserDetails(userId, "student", "encoded", 1,
                List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), true, true);
        var authentication = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());

        controller.syncPresence(authentication);

        verify(service).assertMessagingEligible(userId);
        verify(presence).sendCurrentPresenceTo(userId, "student");
        verifyNoMoreInteractions(messaging);
    }

    private DirectMessageConversationResponse conversation(UUID id, UUID otherId, String otherUsername, long unread) {
        return new DirectMessageConversationResponse(
                id, null, null, null, otherId, otherUsername, "Hello live", Instant.now(), unread,
                Instant.now(), "APPLICATION", null, null);
    }
}
