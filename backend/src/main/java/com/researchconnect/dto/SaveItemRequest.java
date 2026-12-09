package com.researchconnect.dto;

import com.researchconnect.enums.SavedItemType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record SaveItemRequest(
        @NotNull SavedItemType itemType,
        @NotNull UUID itemId
) {
}
