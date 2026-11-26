package com.researchconnect.dto;

import com.researchconnect.enums.AdminAffiliationVerificationDecision;
import com.researchconnect.enums.VerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record AdminAffiliationVerificationDecisionResponse(

        UUID verificationRecordId,

        UUID affiliationId,

        VerificationStatus verificationStatus,

        AdminAffiliationVerificationDecision decision,

        String decisionReason,

        UUID reviewerId,

        Instant reviewedAt

) {
}