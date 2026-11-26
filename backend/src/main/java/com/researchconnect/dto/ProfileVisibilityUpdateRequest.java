package com.researchconnect.dto;

import com.researchconnect.enums.ProfileVisibility;
import jakarta.validation.constraints.NotNull;

public record ProfileVisibilityUpdateRequest(

        @NotNull(message = "Profile visibility is required.")
        ProfileVisibility visibility

) {
}