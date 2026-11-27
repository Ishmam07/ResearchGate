package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminUserAffiliationSummary(
        UUID affiliationId,
        String institutionCode,
        String institutionName,
        String departmentName,
        String programName,
        AffiliationType affiliationType,
        AffiliationVerificationStatus verificationStatus,
        boolean current,
        Instant submittedAt,
        Instant verifiedAt
) {
}
