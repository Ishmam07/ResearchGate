package com.researchconnect.dto;

import com.researchconnect.enums.ProfileVisibility;

import java.time.Instant;

public record AdminUserProfileSummary(
        String displayName,
        String biography,
        ProfileVisibility visibility,
        Instant updatedAt
) {
}
