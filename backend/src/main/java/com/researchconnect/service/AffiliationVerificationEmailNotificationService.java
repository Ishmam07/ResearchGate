package com.researchconnect.service;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.VerificationRecord;

import java.time.Instant;
import java.util.UUID;

public interface AffiliationVerificationEmailNotificationService {

    void queueDecisionNotification(
            VerificationRecord verificationRecord,
            Affiliation affiliation
    );

    void dispatchNotification(UUID notificationId);

    int purgeTerminalNotifications(Instant createdBefore);
}
