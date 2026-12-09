package com.researchconnect.service.impl;

import com.researchconnect.entity.CollaborationEmailOutbox;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.CollaborationEmailEventType;
import com.researchconnect.enums.NotificationDeliveryStatus;
import com.researchconnect.repository.CollaborationEmailOutboxRepository;
import com.researchconnect.service.CollaborationEmailNotificationService;
import com.researchconnect.service.NotificationEmailService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CollaborationEmailNotificationServiceImpl
        implements CollaborationEmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(
            CollaborationEmailNotificationServiceImpl.class
    );

    private static final int MAX_DELIVERY_ATTEMPTS = 8;

    private static final List<Duration> RETRY_DELAYS = List.of(
            Duration.ofMinutes(1),
            Duration.ofMinutes(5),
            Duration.ofMinutes(15),
            Duration.ofHours(1),
            Duration.ofHours(6),
            Duration.ofHours(12),
            Duration.ofHours(24)
    );

    private final CollaborationEmailOutboxRepository outboxRepository;
    private final NotificationEmailService emailService;
    private final Clock clock;

    public CollaborationEmailNotificationServiceImpl(
            CollaborationEmailOutboxRepository outboxRepository,
            NotificationEmailService emailService,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void queueApplicationSubmitted(OpportunityApplication application) {
        requireApplication(application);
        queue(
                CollaborationEmailEventType.APPLICATION_RECEIVED,
                application.getOpportunity().getCreator(),
                application.getApplicant(),
                application.getOpportunity().getId(),
                application.getId(),
                null,
                application.getOpportunity().getTitle(),
                application.getOpportunityRole().getRoleName(),
                null
        );
    }

    @Override
    @Transactional
    public void queueApplicationStatusChanged(OpportunityApplication application) {
        requireApplication(application);
        queue(
                CollaborationEmailEventType.APPLICATION_STATUS_CHANGED,
                application.getApplicant(),
                application.getOpportunity().getCreator(),
                application.getOpportunity().getId(),
                application.getId(),
                null,
                application.getOpportunity().getTitle(),
                application.getOpportunityRole().getRoleName(),
                application.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueApplicationWithdrawn(OpportunityApplication application) {
        requireApplication(application);
        queue(
                CollaborationEmailEventType.APPLICATION_WITHDRAWN,
                application.getOpportunity().getCreator(),
                application.getApplicant(),
                application.getOpportunity().getId(),
                application.getId(),
                null,
                application.getOpportunity().getTitle(),
                application.getOpportunityRole().getRoleName(),
                application.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueInvitationReceived(OpportunityInvitation invitation) {
        requireInvitation(invitation);
        queue(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_RECEIVED,
                invitation.getInvitee(),
                invitation.getInviter(),
                invitation.getOpportunity().getId(),
                null,
                invitation.getId(),
                invitation.getOpportunity().getTitle(),
                invitation.getOpportunityRole().getRoleName(),
                null
        );
    }

    @Override
    @Transactional
    public void queueInvitationDecision(OpportunityInvitation invitation) {
        requireInvitation(invitation);
        queue(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_DECIDED,
                invitation.getInviter(),
                invitation.getInvitee(),
                invitation.getOpportunity().getId(),
                null,
                invitation.getId(),
                invitation.getOpportunity().getTitle(),
                invitation.getOpportunityRole().getRoleName(),
                invitation.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueInvitationCancelled(OpportunityInvitation invitation) {
        requireInvitation(invitation);
        queue(
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_CANCELLED,
                invitation.getInvitee(),
                invitation.getInviter(),
                invitation.getOpportunity().getId(),
                null,
                invitation.getId(),
                invitation.getOpportunity().getTitle(),
                invitation.getOpportunityRole().getRoleName(),
                invitation.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueProjectInvitationReceived(ResearchProjectInvitation invitation) {
        requireProjectInvitation(invitation);
        queueProject(
                CollaborationEmailEventType.PROJECT_INVITATION_RECEIVED,
                invitation.getInvitee(), invitation.getInviter(), invitation, null
        );
    }

    @Override
    @Transactional
    public void queueProjectInvitationDecision(ResearchProjectInvitation invitation) {
        requireProjectInvitation(invitation);
        queueProject(
                CollaborationEmailEventType.PROJECT_INVITATION_DECIDED,
                invitation.getInviter(), invitation.getInvitee(), invitation,
                invitation.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueProjectInvitationCancelled(ResearchProjectInvitation invitation) {
        requireProjectInvitation(invitation);
        queueProject(
                CollaborationEmailEventType.PROJECT_INVITATION_CANCELLED,
                invitation.getInvitee(), invitation.getInviter(), invitation,
                invitation.getStatus().name()
        );
    }

    @Override
    @Transactional
    public void queueProjectUpdate(
            CollaborationEmailEventType eventType,
            User recipient,
            User actor,
            com.researchconnect.entity.ResearchProject project,
            String relatedRecordType,
            UUID relatedRecordId,
            String relatedRecordTitle,
            String eventStatus,
            String detail
    ) {
        if (eventType == null || !eventType.name().startsWith("PROJECT_")
                || eventType.name().startsWith("PROJECT_INVITATION_")) {
            throw new IllegalArgumentException("A Project collaboration update event is required.");
        }
        if (recipient == null || actor == null || project == null || project.getId() == null
                || project.getTitle() == null || relatedRecordId == null
                || relatedRecordType == null || relatedRecordType.isBlank()
                || relatedRecordTitle == null || relatedRecordTitle.isBlank()
                || eventStatus == null || eventStatus.isBlank()) {
            throw new IllegalArgumentException("Project update notification context is incomplete.");
        }
        if (recipient.getId().equals(actor.getId())
                || recipient.getAccountStatus() != AccountStatus.ACTIVE) return;
        if (recipient.getEmail() == null || recipient.getEmail().isBlank()
                || recipient.getUsername() == null || recipient.getUsername().isBlank()
                || actor.getUsername() == null || actor.getUsername().isBlank()) {
            throw new IllegalArgumentException("Project notification participants must have valid identities.");
        }
        CollaborationEmailOutbox notification = new CollaborationEmailOutbox();
        notification.setEventType(eventType);
        notification.setEventStatus(eventStatus);
        notification.setRecipientUserId(recipient.getId());
        notification.setActorUserId(actor.getId());
        notification.setRecipientEmail(recipient.getEmail());
        notification.setRecipientUsername(recipient.getUsername());
        notification.setActorUsername(actor.getUsername());
        notification.setProjectId(project.getId());
        notification.setProjectTitle(project.getTitle());
        notification.setRelatedRecordType(relatedRecordType.trim());
        notification.setRelatedRecordId(relatedRecordId);
        notification.setRelatedRecordTitle(relatedRecordTitle.trim());
        notification.setNotificationDetail(detail == null ? null : detail.trim().substring(0, Math.min(detail.trim().length(), 500)));
        notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
        notification.setAttemptCount(0);
        notification.setNextAttemptAt(clock.instant());
        outboxRepository.save(notification);
    }

    private void queueProject(
            CollaborationEmailEventType eventType,
            User recipient,
            User actor,
            ResearchProjectInvitation invitation,
            String eventStatus
    ) {
        if (recipient != null && recipient.getAccountStatus() != AccountStatus.ACTIVE) return;
        if (recipient == null || actor == null
                || recipient.getId() == null || actor.getId() == null
                || recipient.getEmail() == null || recipient.getEmail().isBlank()
                || recipient.getUsername() == null || recipient.getUsername().isBlank()
                || actor.getUsername() == null || actor.getUsername().isBlank()) {
            throw new IllegalArgumentException("Both Project notification participants must have valid identities.");
        }
        CollaborationEmailOutbox notification = new CollaborationEmailOutbox();
        notification.setEventType(eventType);
        notification.setEventStatus(eventStatus);
        notification.setRecipientUserId(recipient.getId());
        notification.setActorUserId(actor.getId());
        notification.setRecipientEmail(recipient.getEmail());
        notification.setRecipientUsername(recipient.getUsername());
        notification.setActorUsername(actor.getUsername());
        notification.setProjectId(invitation.getProject().getId());
        notification.setProjectTitle(invitation.getProject().getTitle());
        notification.setInvitationId(invitation.getId());
        notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
        notification.setAttemptCount(0);
        notification.setNextAttemptAt(clock.instant());
        outboxRepository.save(notification);
    }

    private void requireProjectInvitation(ResearchProjectInvitation invitation) {
        if (invitation == null || invitation.getId() == null
                || invitation.getProject() == null
                || invitation.getInviter() == null
                || invitation.getInvitee() == null
                || invitation.getProject().getTitle() == null) {
            throw new IllegalArgumentException("A persisted Project invitation is required.");
        }
    }

    private void queue(
            CollaborationEmailEventType eventType,
            User recipient,
            User actor,
            UUID opportunityId,
            UUID applicationId,
            UUID invitationId,
            String opportunityTitle,
            String opportunityRoleName,
            String eventStatus
    ) {
        if (recipient != null && recipient.getAccountStatus() != AccountStatus.ACTIVE) {
            return;
        }
        if (recipient == null || actor == null
                || recipient.getId() == null || actor.getId() == null
                || recipient.getEmail() == null || recipient.getEmail().isBlank()
                || recipient.getUsername() == null || recipient.getUsername().isBlank()
                || actor.getUsername() == null || actor.getUsername().isBlank()) {
            throw new IllegalArgumentException(
                    "Both collaboration notification participants must have valid identities."
            );
        }

        CollaborationEmailOutbox notification = new CollaborationEmailOutbox();
        notification.setEventType(eventType);
        notification.setEventStatus(eventStatus);
        notification.setRecipientUserId(recipient.getId());
        notification.setActorUserId(actor.getId());
        notification.setRecipientEmail(recipient.getEmail());
        notification.setRecipientUsername(recipient.getUsername());
        notification.setActorUsername(actor.getUsername());
        notification.setOpportunityId(opportunityId);
        notification.setApplicationId(applicationId);
        notification.setInvitationId(invitationId);
        notification.setOpportunityTitle(opportunityTitle);
        notification.setOpportunityRoleName(opportunityRoleName);
        notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
        notification.setAttemptCount(0);
        notification.setNextAttemptAt(clock.instant());

        // This row joins the application/invitation transaction. A rolled-back
        // action cannot leave an email describing a state that never committed.
        outboxRepository.save(notification);
    }

    @Override
    @Transactional
    public void dispatchNotification(UUID notificationId) {
        if (notificationId == null) {
            return;
        }

        CollaborationEmailOutbox notification =
                outboxRepository.findByIdForUpdate(notificationId).orElse(null);

        if (notification == null
                || notification.getDeliveryStatus() != NotificationDeliveryStatus.PENDING) {
            return;
        }

        Instant now = clock.instant();
        if (notification.getNextAttemptAt().isAfter(now)) {
            return;
        }

        int attempt = notification.getAttemptCount() + 1;
        try {
            if (notification.getEventType().name().startsWith("PROJECT_INVITATION_")) {
                emailService.sendProjectInvitationEmail(
                        notification.getEventType(),
                        notification.getRecipientEmail(),
                        notification.getRecipientUsername(),
                        notification.getActorUsername(),
                        notification.getProjectTitle(),
                        notification.getEventStatus(),
                        notification.getProjectId(),
                        notification.getInvitationId()
                );
            } else if (notification.getEventType().name().startsWith("PROJECT_")) {
                emailService.sendProjectCollaborationUpdateEmail(
                        notification.getEventType(),
                        notification.getRecipientEmail(),
                        notification.getRecipientUsername(),
                        notification.getActorUsername(),
                        notification.getProjectTitle(),
                        notification.getRelatedRecordType(),
                        notification.getRelatedRecordTitle(),
                        notification.getEventStatus(),
                        notification.getProjectId(),
                        notification.getRelatedRecordId()
                );
            } else {
                emailService.sendCollaborationEventEmail(
                        notification.getEventType(),
                        notification.getRecipientEmail(),
                        notification.getRecipientUsername(),
                        notification.getActorUsername(),
                        notification.getOpportunityTitle(),
                        notification.getOpportunityRoleName(),
                        notification.getEventStatus(),
                        notification.getOpportunityId(),
                        notification.getApplicationId(),
                        notification.getInvitationId()
                );
            }

            notification.setDeliveryStatus(NotificationDeliveryStatus.SENT);
            notification.setAttemptCount(attempt);
            notification.setSentAt(now);
            notification.setLastError(null);

        } catch (RuntimeException exception) {
            notification.setAttemptCount(attempt);
            notification.setLastError(
                    exception.getClass().getSimpleName() + ": Email delivery failed."
            );

            if (attempt >= MAX_DELIVERY_ATTEMPTS) {
                notification.setDeliveryStatus(NotificationDeliveryStatus.DEAD);
                log.error(
                        "Collaboration email notification {} reached maximum delivery attempts.",
                        notification.getId()
                );
            } else {
                notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
                Duration retryDelay = RETRY_DELAYS.get(
                        Math.min(attempt - 1, RETRY_DELAYS.size() - 1)
                );
                notification.setNextAttemptAt(now.plus(retryDelay));
            }
        }
    }

    @Override
    @Transactional
    public int purgeTerminalNotifications(Instant createdBefore) {
        if (createdBefore == null) {
            throw new IllegalArgumentException("Notification retention cutoff is required.");
        }
        return outboxRepository.deleteTerminalNotificationsCreatedBefore(createdBefore);
    }

    private void requireApplication(OpportunityApplication application) {
        if (application == null || application.getId() == null
                || application.getOpportunity() == null
                || application.getOpportunityRole() == null
                || application.getApplicant() == null
                || application.getOpportunity().getCreator() == null) {
            throw new IllegalArgumentException("A persisted opportunity application is required.");
        }
    }

    private void requireInvitation(OpportunityInvitation invitation) {
        if (invitation == null || invitation.getId() == null
                || invitation.getOpportunity() == null
                || invitation.getOpportunityRole() == null
                || invitation.getInviter() == null
                || invitation.getInvitee() == null) {
            throw new IllegalArgumentException("A persisted opportunity invitation is required.");
        }
    }
}
