package com.researchconnect.security;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import com.researchconnect.service.DirectMessageService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class DirectMessagingInboundChannelInterceptorTest {

    private final DirectMessageService directMessageService = mock(DirectMessageService.class);
    private final DirectMessagingInboundChannelInterceptor interceptor =
            new DirectMessagingInboundChannelInterceptor(directMessageService);
    private final MessageChannel channel = mock(MessageChannel.class);

    @Test
    void authenticatedStudentCanConnectAndSubscribeToOwnUserQueues() {
        var student = authentication("student", "ROLE_STUDENT");
        assertDoesNotThrow(() -> interceptor.preSend(message(StompCommand.CONNECT, student, null), channel));
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, student, "/user/queue/messages"), channel));
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, student, "/user/queue/typing"), channel));
    }

    @Test
    void unauthenticatedAndAdminSessionsCannotConnect() {
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.CONNECT, null, null), channel));
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.CONNECT, authentication("admin", "ROLE_ADMIN"), null), channel));
    }

    @Test
    void clientsCannotSubscribeToOtherUsersOrPublicBrokerDestinations() {
        var student = authentication("student", "ROLE_STUDENT");
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.SUBSCRIBE, student, "/user/other-user/queue/messages"), channel));
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.SUBSCRIBE, student, "/topic/messages"), channel));
    }

    @Test
    void clientCanSendOnlyToConversationActionsAndPresenceSync() {
        var student = authentication("student", "ROLE_STUDENT");
        String conversationId = "c1b2b004-6527-4d83-9b82-7f5c2b82f105";
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SEND, student, "/app/messages/" + conversationId + "/send"), channel));
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SEND, student, "/app/messages/" + conversationId + "/typing"), channel));
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SEND, student, "/app/messages/presence/sync"), channel));
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.SEND, student, "/app/admin/users"), channel));
        assertThrows(AccessDeniedException.class,
                () -> interceptor.preSend(message(StompCommand.SEND, student, "/app/messages/not-a-uuid/send"), channel));
    }

    @Test
    void currentAccountEligibilityIsRecheckedForEachConnectionAndSubscription() {
        var student = authentication("student", "ROLE_STUDENT");
        assertDoesNotThrow(() -> interceptor.preSend(message(StompCommand.CONNECT, student, null), channel));
        assertDoesNotThrow(() -> interceptor.preSend(
                message(StompCommand.SUBSCRIBE, student, "/user/queue/messages"), channel));
        org.mockito.Mockito.verify(directMessageService, org.mockito.Mockito.times(2))
                .assertMessagingEligible(((ResearchConnectUserDetails) student.getPrincipal()).getUserId());
    }

    @Test
    void revokedCurrentAffiliationBlocksAnExistingSocketFromSendingAgain() {
        var student = authentication("student", "ROLE_STUDENT");
        org.mockito.Mockito.doThrow(new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN, "A current Admin-verified DIU affiliation is required."))
                .when(directMessageService).assertMessagingEligible(
                        ((ResearchConnectUserDetails) student.getPrincipal()).getUserId());
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> interceptor.preSend(message(StompCommand.SEND, student,
                        "/app/messages/4f533482-fc76-4834-84d9-12a1f17eb5b4/send"), channel));
    }

    private UsernamePasswordAuthenticationToken authentication(String username, String role) {
        var principal = new ResearchConnectUserDetails(
                java.util.UUID.randomUUID(), username, "encoded", 1,
                List.of(new SimpleGrantedAuthority(role)), true, true);
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    private Message<byte[]> message(StompCommand command, UsernamePasswordAuthenticationToken principal, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setUser(principal);
        accessor.setSessionId("test-session");
        if (destination != null) accessor.setDestination(destination);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }
}
