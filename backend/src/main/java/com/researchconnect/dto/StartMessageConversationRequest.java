package com.researchconnect.dto;

import jakarta.validation.constraints.AssertTrue;
import java.util.UUID;

/** Starts either a legacy accepted-application thread or a Project-member thread. */
public record StartMessageConversationRequest(
        UUID applicationId,
        UUID projectId,
        UUID memberUserId
) {
    @AssertTrue(message = "Provide exactly one applicationId or projectId.")
    public boolean isValidConversationTarget() {
        return (applicationId != null && projectId == null && memberUserId == null)
                || (applicationId == null && projectId != null);
    }
}
