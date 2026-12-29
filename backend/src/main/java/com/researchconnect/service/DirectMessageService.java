package com.researchconnect.service;

import com.researchconnect.dto.DirectMessageConversationPageResponse;
import com.researchconnect.dto.DirectMessageConversationResponse;
import com.researchconnect.dto.DirectMessagePageResponse;
import com.researchconnect.dto.SendDirectMessageRequest;

import java.util.UUID;

public interface DirectMessageService {
    DirectMessageConversationResponse startConversation(UUID authenticatedUserId, UUID applicationId);
    DirectMessageConversationResponse startProjectConversation(UUID authenticatedUserId, UUID projectId, UUID memberUserId);
    DirectMessageConversationPageResponse getMyConversations(UUID authenticatedUserId, int page, int size);
    long getUnreadMessageCount(UUID authenticatedUserId);
    void assertMessagingEligible(UUID authenticatedUserId);
    DirectMessageConversationResponse getConversation(UUID authenticatedUserId, UUID conversationId);
    DirectMessagePageResponse getMessages(UUID authenticatedUserId, UUID conversationId, int page, int size);
    DirectMessageResponseWithConversation sendMessage(UUID authenticatedUserId, UUID conversationId, SendDirectMessageRequest request);
    void markConversationRead(UUID authenticatedUserId, UUID conversationId);

    record DirectMessageResponseWithConversation(
            com.researchconnect.dto.DirectMessageResponse message,
            long unreadCount,
            String otherParticipantUsername,
            long senderUnreadCount
    ) {}
}
