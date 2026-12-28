package com.researchconnect.dto;

import java.util.UUID;

public record DirectMessagingErrorEvent(String message, UUID conversationId) {}
