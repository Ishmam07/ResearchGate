package com.researchconnect.service.impl;

import com.researchconnect.dto.DirectMessagePresenceEvent;
import com.researchconnect.repository.DirectMessageConversationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.security.Principal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DirectMessagePresenceRegistryTest {

    @Test
    void presenceRemainsOnlineUntilTheUsersLastBrowserSessionDisconnects() {
        DirectMessageConversationRepository conversations = mock(DirectMessageConversationRepository.class);
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        DirectMessagePresenceRegistry registry = new DirectMessagePresenceRegistry(conversations, messaging);
        UUID userId = UUID.randomUUID();
        Principal user = () -> "researcher";
        when(conversations.findUserIdByUsername("researcher")).thenReturn(Optional.of(userId));
        when(conversations.findPeerUsernames(userId)).thenReturn(List.of("collaborator"));

        registry.register(user, "browser-tab-one");
        registry.register(user, "browser-tab-two");
        assertTrue(registry.isOnline("researcher"));
        verify(messaging, times(1)).convertAndSendToUser(
                eq("collaborator"), eq("/queue/presence"),
                eq(new DirectMessagePresenceEvent("researcher", true)));

        clearInvocations(messaging, conversations);
        registry.unregister(user, "browser-tab-one");
        assertTrue(registry.isOnline("researcher"));
        verify(messaging, org.mockito.Mockito.never()).convertAndSendToUser(
                eq("collaborator"), eq("/queue/presence"), org.mockito.ArgumentMatchers.any());

        registry.unregister(user, "browser-tab-two");
        assertFalse(registry.isOnline("researcher"));
        verify(messaging, times(1)).convertAndSendToUser(
                eq("collaborator"), eq("/queue/presence"),
                eq(new DirectMessagePresenceEvent("researcher", false)));
    }
}
