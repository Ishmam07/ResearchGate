package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminAffiliationVerificationQueueItem(

        UUID verificationRecordId,

        UUID affiliationId,

        UUID userId,

        String username,

        String email,

        String institutionCode,

        String institutionName,

        String departmentName,

        String programName,

        AffiliationType affiliationType,

        VerificationClaimType claimType,

        VerificationStatus verificationStatus,

        Instant submittedAt,

        String documentContentType,

        long documentFileSizeBytes,

        Instant documentUploadedAt

) {
}
