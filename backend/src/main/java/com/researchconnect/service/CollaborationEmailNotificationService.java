package com.researchconnect.service;

import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.User;
import com.researchconnect.enums.CollaborationEmailEventType;

import java.time.Instant;
import java.util.UUID;

public interface CollaborationEmailNotificationService {

    void queueApplicationSubmitted(OpportunityApplication application);

    void queueApplicationStatusChanged(OpportunityApplication application);

    void queueApplicationWithdrawn(OpportunityApplication application);

    void queueInvitationReceived(OpportunityInvitation invitation);

    void queueInvitationDecision(OpportunityInvitation invitation);

    void queueInvitationCancelled(OpportunityInvitation invitation);

    void queueProjectInvitationReceived(com.researchconnect.entity.ResearchProjectInvitation invitation);

    void queueProjectInvitationDecision(com.researchconnect.entity.ResearchProjectInvitation invitation);

    void queueProjectInvitationCancelled(com.researchconnect.entity.ResearchProjectInvitation invitation);

    void queueProjectUpdate(CollaborationEmailEventType eventType, User recipient, User actor,
                            ResearchProject project, String relatedRecordType, UUID relatedRecordId,
                            String relatedRecordTitle, String eventStatus, String detail);

    void dispatchNotification(UUID notificationId);

    int purgeTerminalNotifications(Instant createdBefore);
}
