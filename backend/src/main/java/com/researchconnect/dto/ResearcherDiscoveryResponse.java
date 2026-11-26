package com.researchconnect.dto;

import com.researchconnect.enums.ResearchFocusCategory;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResearcherDiscoveryResponse(

        UUID userId,

        String username,

        String displayName,

        String biography,

        List<FocusArea> focusAreas,

        Instant updatedAt

) {

    public record FocusArea(

            ResearchFocusCategory category,

            String name

    ) {
    }
}