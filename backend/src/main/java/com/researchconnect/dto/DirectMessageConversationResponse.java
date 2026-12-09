package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageConversationResponse(
        UUID id,
        UUID applicationId,
        UUID opportunityId,
        String opportunityTitle,
        UUID otherParticipantUserId,
        String otherParticipantUsername,
        String lastMessagePreview,
        Instant lastMessageAt,
        long unreadCount,
        Instant createdAt,
        String conversationType,
        UUID projectId,
        String projectTitle
) {
}
