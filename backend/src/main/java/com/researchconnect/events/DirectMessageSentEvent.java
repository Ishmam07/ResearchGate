package com.researchconnect.events;

import java.util.UUID;

/** Published inside the message transaction for optional downstream notification handling. */
public record DirectMessageSentEvent(
        UUID recipientUserId,
        UUID senderUserId,
        UUID conversationId,
        String preview
) {
}
