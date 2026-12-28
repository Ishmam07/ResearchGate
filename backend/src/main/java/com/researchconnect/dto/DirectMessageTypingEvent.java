package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record DirectMessageTypingEvent(UUID conversationId, String username, boolean typing, Instant updatedAt) {}
