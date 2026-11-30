package com.researchconnect.service;

import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;

import java.time.Instant;
import java.util.UUID;

public interface CollaborationEmailNotificationService {

    void queueApplicationSubmitted(OpportunityApplication application);

    void queueApplicationStatusChanged(OpportunityApplication application);

    void queueApplicationWithdrawn(OpportunityApplication application);

    void queueInvitationReceived(OpportunityInvitation invitation);

    void queueInvitationDecision(OpportunityInvitation invitation);

    void queueInvitationCancelled(OpportunityInvitation invitation);

    void dispatchNotification(UUID notificationId);

    int purgeTerminalNotifications(Instant createdBefore);
}
