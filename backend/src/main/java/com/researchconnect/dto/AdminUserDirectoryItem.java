package com.researchconnect.dto;

import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationVerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminUserDirectoryItem(
        UUID userId,
        String username,
        String email,
        String displayName,
        AccountType accountType,
        AccountStatus accountStatus,
        String departmentName,
        String programName,
        AffiliationVerificationStatus affiliationVerificationStatus,
        Instant emailVerifiedAt,
        Instant registeredAt,
        Instant lastLoginAt
) {
}
