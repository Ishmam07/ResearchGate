package com.researchconnect.dto;

import com.researchconnect.enums.ProfileVisibility;

import java.time.Instant;

public record ProfileVisibilityResponse(

        ProfileVisibility visibility,

        Instant updatedAt

) {
}