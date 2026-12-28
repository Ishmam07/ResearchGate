package com.researchconnect.controller;

import com.researchconnect.dto.DirectMessageReadReceiptEvent;
import com.researchconnect.dto.DirectMessageRealtimeEvent;
import com.researchconnect.dto.DirectMessageResponse;
import com.researchconnect.dto.DirectMessageTypingEvent;
import com.researchconnect.dto.DirectMessagingErrorEvent;
import com.researchconnect.dto.DirectMessageWebSocketSendRequest;
import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.DirectMessageService;
import com.researchconnect.service.impl.DirectMessagePresenceRegistry;
import jakarta.validation.Valid;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.Instant;
import java.util.UUID;

@Controller
public class DirectMessageWebSocketController {

    private final DirectMessageService directMessageService;
    private final SimpMessagingTemplate messagingTemplate;
    private final DirectMessagePresenceRegistry presenceRegistry;

    public DirectMessageWebSocketController(
            DirectMessageService directMessageService,
            SimpMessagingTemplate messagingTemplate,
            DirectMessagePresenceRegistry presenceRegistry
    ) {
        this.directMessageService = directMessageService;
        this.messagingTemplate = messagingTemplate;
        this.presenceRegistry = presenceRegistry;
    }

    @MessageMapping("/messages/{conversationId}/send")
    public void sendMessage(
            @DestinationVariable UUID conversationId,
            @Valid @Payload DirectMessageWebSocketSendRequest request,
            Principal principal
    ) {
        ResearchConnectUserDetails sender = userDetails(principal);
        var persisted = directMessageService.sendMessage(
                sender.getUserId(), conversationId, new SendDirectMessageRequest(request.content()));
        DirectMessageResponse message = persisted.message();

        Instant sentAt = message.createdAt() == null ? Instant.now() : message.createdAt();
        String preview = message.content().length() <= 160
                ? message.content() : message.content().substring(0, 157) + "...";

        messagingTemplate.convertAndSendToUser(sender.getUsername(), "/queue/messages",
                new DirectMessageRealtimeEvent(conversationId, message, persisted.senderUnreadCount(), preview, sentAt, request.clientMessageId()));
        DirectMessageResponse recipientMessage = new DirectMessageResponse(
                message.id(), message.conversationId(), message.senderUserId(), message.senderUsername(),
                message.content(), message.createdAt(), message.readAt(), false
        );
        messagingTemplate.convertAndSendToUser(persisted.otherParticipantUsername(), "/queue/messages",
                new DirectMessageRealtimeEvent(conversationId, recipientMessage, persisted.unreadCount(), preview, sentAt, null));
    }

    @MessageMapping("/messages/{conversationId}/typing")
    public void typing(
            @DestinationVariable UUID conversationId,
            @Payload TypingStateRequest request,
            Principal principal
    ) {
        ResearchConnectUserDetails sender = userDetails(principal);
        var conversation = directMessageService.getConversation(sender.getUserId(), conversationId);
        directMessageService.assertMessagingEligible(conversation.otherParticipantUserId());
        messagingTemplate.convertAndSendToUser(conversation.otherParticipantUsername(), "/queue/typing",
                new DirectMessageTypingEvent(conversationId, sender.getUsername(), request.typing(), Instant.now()));
    }

    @MessageMapping("/messages/{conversationId}/read")
    public void markRead(@DestinationVariable UUID conversationId, Principal principal) {
        ResearchConnectUserDetails reader = userDetails(principal);
        var conversation = directMessageService.getConversation(reader.getUserId(), conversationId);
        directMessageService.assertMessagingEligible(conversation.otherParticipantUserId());
        directMessageService.markConversationRead(reader.getUserId(), conversationId);
        DirectMessageReadReceiptEvent event = new DirectMessageReadReceiptEvent(
                conversationId, reader.getUserId(), reader.getUsername(), Instant.now());
        messagingTemplate.convertAndSendToUser(conversation.otherParticipantUsername(), "/queue/read-receipts", event);
        messagingTemplate.convertAndSendToUser(reader.getUsername(), "/queue/read-receipts", event);
    }

    @MessageMapping("/messages/presence/sync")
    public void syncPresence(Principal principal) {
        ResearchConnectUserDetails user = userDetails(principal);
        directMessageService.assertMessagingEligible(user.getUserId());
        presenceRegistry.sendCurrentPresenceTo(user.getUserId(), user.getUsername());
    }

    @MessageExceptionHandler
    public void handleMessagingException(Exception exception, Principal principal) {
        if (principal == null) return;
        String message = "Your message could not be delivered. Check the conversation and try again.";
        if (exception instanceof org.springframework.web.server.ResponseStatusException response
                && response.getReason() != null && !response.getReason().isBlank()) {
            message = response.getReason();
        } else if (exception instanceof org.springframework.messaging.MessagingException
                && exception.getCause() != null) {
            message = exception.getCause().getMessage();
        }
        messagingTemplate.convertAndSendToUser(principal.getName(), "/queue/errors",
                new DirectMessagingErrorEvent(message, null));
    }

    private ResearchConnectUserDetails userDetails(Principal principal) {
        if (principal instanceof Authentication authentication
                && authentication.getPrincipal() instanceof ResearchConnectUserDetails details
                && authentication.isAuthenticated()) {
            return details;
        }
        throw new org.springframework.security.access.AccessDeniedException("An authenticated researcher session is required.");
    }

    public record TypingStateRequest(boolean typing) {}
}
