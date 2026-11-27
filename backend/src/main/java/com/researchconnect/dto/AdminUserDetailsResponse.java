package com.researchconnect.dto;

import com.researchconnect.enums.AccountStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AdminUserDetailsResponse(
        UUID userId,
        String username,
        String email,
        AccountStatus accountStatus,
        Instant emailVerifiedAt,
        Instant registeredAt,
        Instant updatedAt,
        Instant lastLoginAt,
        List<String> roles,
        AdminUserProfileSummary profile,
        List<AdminUserAffiliationSummary> affiliations
) {

    public AdminUserDetailsResponse {
        roles = List.copyOf(roles);
        affiliations = List.copyOf(affiliations);
    }
}
