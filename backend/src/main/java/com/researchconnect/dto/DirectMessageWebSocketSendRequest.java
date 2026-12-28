package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** A realtime send request with a client correlation id for its persistence acknowledgement. */
public record DirectMessageWebSocketSendRequest(
        @NotNull UUID clientMessageId,
        @NotBlank @Size(max = 5000) String content
) {
}
