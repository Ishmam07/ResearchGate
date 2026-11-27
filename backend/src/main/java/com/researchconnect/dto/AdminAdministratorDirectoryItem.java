package com.researchconnect.dto;

import com.researchconnect.enums.AccountStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminAdministratorDirectoryItem(
        UUID userId,
        String username,
        String email,
        String displayName,
        AccountStatus accountStatus,
        Instant emailVerifiedAt,
        Instant registeredAt,
        Instant lastLoginAt,
        Instant adminRoleGrantedAt
) {
}
