package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageReadReceiptEvent(
        UUID conversationId, UUID readerUserId, String readerUsername, Instant readAt
) {}
