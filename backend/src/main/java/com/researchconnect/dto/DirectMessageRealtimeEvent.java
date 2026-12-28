package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageRealtimeEvent(
        UUID conversationId,
        DirectMessageResponse message,
        long unreadCount,
        String lastMessagePreview,
        Instant lastMessageAt,
        UUID clientMessageId
) {}
