package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record InAppNotificationResponse(
        UUID id,
        String notificationType,
        String title,
        String body,
        String resourceType,
        UUID resourceId,
        String actorUsername,
        Instant readAt,
        Instant createdAt,
        boolean read
) {
}
