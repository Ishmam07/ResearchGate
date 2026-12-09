package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageResponse(
        UUID id,
        UUID conversationId,
        UUID senderUserId,
        String senderUsername,
        String content,
        Instant createdAt,
        Instant readAt,
        boolean ownMessage
) {
}
