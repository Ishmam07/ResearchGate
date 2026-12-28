package com.researchconnect.security;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import com.researchconnect.service.DirectMessageService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Set;
import java.util.UUID;

/** Restricts STOMP subscriptions and client SEND frames to the authenticated researcher messaging contract. */
@Component
public class DirectMessagingInboundChannelInterceptor implements ChannelInterceptor {

    private final DirectMessageService directMessageService;

    public DirectMessagingInboundChannelInterceptor(DirectMessageService directMessageService) {
        this.directMessageService = directMessageService;
    }

    private static final Set<String> ALLOWED_SUBSCRIPTIONS = Set.of(
            "/user/queue/messages",
            "/user/queue/typing",
            "/user/queue/read-receipts",
            "/user/queue/presence",
            "/user/queue/errors"
    );

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            requireResearcher(accessor.getUser());
            return message;
        }

        if (command == StompCommand.SUBSCRIBE) {
            requireResearcher(accessor.getUser());
            if (!ALLOWED_SUBSCRIPTIONS.contains(accessor.getDestination())) {
                throw new AccessDeniedException("This messaging subscription is not permitted.");
            }
            return message;
        }

        if (command == StompCommand.SEND) {
            requireResearcher(accessor.getUser());
            String destination = accessor.getDestination();
            if (!isAllowedSendDestination(destination)) {
                throw new AccessDeniedException("This messaging destination is not permitted.");
            }
            return message;
        }

        if (command == StompCommand.DISCONNECT || command == StompCommand.UNSUBSCRIBE) {
            return message;
        }

        throw new AccessDeniedException("This STOMP command is not permitted.");
    }

    private boolean isAllowedSendDestination(String destination) {
        if ("/app/messages/presence/sync".equals(destination)) {
            return true;
        }
        if (destination == null || !destination.startsWith("/app/messages/")) {
            return false;
        }
        String[] parts = destination.substring("/app/messages/".length()).split("/");
        if (parts.length != 2 || !(parts[1].equals("send") || parts[1].equals("typing") || parts[1].equals("read"))) {
            return false;
        }
        try {
            UUID.fromString(parts[0]);
            return true;
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    private void requireResearcher(Principal principal) {
        if (!(principal instanceof Authentication authentication)
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof ResearchConnectUserDetails userDetails)
                || !userDetails.isEnabled() || !userDetails.isAccountNonLocked()) {
            throw new AccessDeniedException("An authenticated Research Gate session is required.");
        }
        boolean researcher = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(authority -> authority.equals("ROLE_STUDENT") || authority.equals("ROLE_FACULTY"));
        if (!researcher || authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"))) {
            throw new AccessDeniedException("Only active Student and Faculty accounts can use real-time messaging.");
        }
        // The HTTP session's granted authorities are a snapshot. Recheck persisted account and DIU affiliation state.
        directMessageService.assertMessagingEligible(userDetails.getUserId());
    }
}
