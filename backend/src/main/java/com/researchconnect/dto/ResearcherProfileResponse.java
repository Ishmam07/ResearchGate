package com.researchconnect.dto;

import com.researchconnect.enums.ProfileVisibility;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ResearcherProfileResponse(

        UUID userId,

        String username,

        String displayName,

        String biography,

        ProfileVisibility profileVisibility,

        List<String> fieldsOfInterest,

        List<String> workingAreas,

        List<String> skills,

        List<String> researchGoals,

        List<String> researchMethods,

        List<String> researchTools,

        Instant updatedAt,

        String avatarUrl

) {
}