package com.researchconnect.service;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.enums.CollaborationEmailEventType;

import java.util.UUID;

import java.time.Instant;

public interface NotificationEmailService {

    void sendCollaborationEventEmail(
            CollaborationEmailEventType eventType,
            String recipientEmail,
            String recipientUsername,
            String actorUsername,
            String opportunityTitle,
            String opportunityRoleName,
            String eventStatus,
            UUID opportunityId,
            UUID applicationId,
            UUID invitationId
    );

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
