package com.researchconnect.dto;

import com.researchconnect.enums.SavedItemType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SavedItemResponse(
        UUID id,
        SavedItemType itemType,
        UUID itemId,
        String title,
        String summary,
        String subtitle,
        UUID ownerUserId,
        String ownerUsername,
        List<ResearcherDiscoveryResponse.FocusArea> researcherFocusAreas,
        boolean itemAvailable,
        Instant savedAt
) {
}
