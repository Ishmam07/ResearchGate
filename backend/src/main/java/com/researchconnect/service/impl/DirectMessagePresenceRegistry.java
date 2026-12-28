package com.researchconnect.service.impl;

import com.researchconnect.dto.DirectMessagePresenceEvent;
import com.researchconnect.repository.DirectMessageConversationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import org.springframework.web.socket.messaging.SessionSubscribeEvent;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;

import java.security.Principal;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class DirectMessagePresenceRegistry {

    private final ConcurrentMap<String, Set<String>> sessionsByUsername = new ConcurrentHashMap<>();
    private final DirectMessageConversationRepository conversationRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public DirectMessagePresenceRegistry(
            DirectMessageConversationRepository conversationRepository,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.conversationRepository = conversationRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void onSessionConnect(SessionConnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        register(event.getUser(), accessor.getSessionId());
    }

    @EventListener
    public void onSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        // Fallback registration is safe for an already-registered session.
        register(event.getUser(), accessor.getSessionId());
    }

    @EventListener
    public void onPresenceSubscription(SessionSubscribeEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        if (!"/user/queue/presence".equals(accessor.getDestination())) return;
        register(event.getUser(), accessor.getSessionId());
    }

    @EventListener
    public void onSessionDisconnected(SessionDisconnectEvent event) {
        unregister(event.getUser(), event.getSessionId());
    }

    public boolean isOnline(String username) {
        Set<String> sessions = sessionsByUsername.get(username);
        return sessions != null && !sessions.isEmpty();
    }

    public void sendCurrentPresenceTo(UUID userId, String username) {
        conversationRepository.findPeerUsernames(userId).forEach(peerUsername ->
                messagingTemplate.convertAndSendToUser(username, "/queue/presence",
                        new DirectMessagePresenceEvent(peerUsername, isOnline(peerUsername))));
    }

    void register(Principal principal, String sessionId) {
        if (principal == null || sessionId == null) return;
        String username = principal.getName();
        AtomicBoolean becameOnline = new AtomicBoolean(false);
        sessionsByUsername.compute(username, (ignored, existing) -> {
            Set<String> sessions = existing == null ? ConcurrentHashMap.newKeySet() : existing;
            boolean wasOffline = sessions.isEmpty();
            sessions.add(sessionId);
            becameOnline.set(wasOffline);
            return sessions;
        });
        if (becameOnline.get()) broadcastPresence(username, true);
    }

    void unregister(Principal principal, String sessionId) {
        if (principal == null || sessionId == null) return;
        String username = principal.getName();
        AtomicBoolean becameOffline = new AtomicBoolean(false);
        sessionsByUsername.computeIfPresent(username, (ignored, sessions) -> {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                becameOffline.set(true);
                return null;
            }
            return sessions;
        });
        if (becameOffline.get()) broadcastPresence(username, false);
    }

    private void broadcastPresence(String username, boolean online) {
        UUID userId = conversationRepository.findUserIdByUsername(username).orElse(null);
        if (userId == null) return;
        DirectMessagePresenceEvent event = new DirectMessagePresenceEvent(username, online);
        conversationRepository.findPeerUsernames(userId).forEach(peer ->
                messagingTemplate.convertAndSendToUser(peer, "/queue/presence", event));
    }
}
