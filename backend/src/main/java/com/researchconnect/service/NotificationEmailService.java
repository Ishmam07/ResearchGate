package com.researchconnect.service;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationStatus;

import java.time.Instant;

public interface NotificationEmailService {

    void sendAffiliationVerificationDecisionEmail(
            String recipientEmail,
            String username,
            String institutionName,
            AffiliationType affiliationType,
            VerificationStatus verificationStatus,
            String decisionReason,
            Instant reviewedAt
    );
}
