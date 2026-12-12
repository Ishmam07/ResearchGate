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
import com.researchconnect.service.InAppNotificationService;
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
    private final InAppNotificationService inAppNotificationService;

    public CollaborationEmailNotificationServiceImpl(
            CollaborationEmailOutboxRepository outboxRepository,
            NotificationEmailService emailService,
            Clock clock,
            InAppNotificationService inAppNotificationService
    ) {
        this.outboxRepository = outboxRepository;
        this.emailService = emailService;
        this.clock = clock;
        this.inAppNotificationService = inAppNotificationService;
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
        if (recipient == null || actor == null || recipient.getId() == null || actor.getId() == null
                || project == null || project.getId() == null || project.getTitle() == null || relatedRecordId == null
                || relatedRecordType == null || relatedRecordType.isBlank()
                || relatedRecordTitle == null || relatedRecordTitle.isBlank()
                || eventStatus == null || eventStatus.isBlank()) {
            throw new IllegalArgumentException("Project update notification context is incomplete.");
        }
        if (recipient.getId().equals(actor.getId())
                || recipient.getAccountStatus() != AccountStatus.ACTIVE) return;
        if (recipient.getUsername() == null || recipient.getUsername().isBlank()
                || actor.getUsername() == null || actor.getUsername().isBlank()) {
            throw new IllegalArgumentException("Project notification participants must have valid identities.");
        }
        createProjectInAppNotification(eventType, recipient, actor, project,
                relatedRecordType, relatedRecordId, relatedRecordTitle, eventStatus, detail);
        if (!eventType.requiresEmail()) {
            return;
        }
        if (recipient.getEmail() == null || recipient.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email-worthy Project updates require a recipient email.");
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
        createNotificationForProjectInvitation(eventType, recipient, actor, invitation, eventStatus);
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

        createOpportunityInAppNotification(eventType, recipient, actor, opportunityId,
                applicationId, invitationId, opportunityTitle, opportunityRoleName, eventStatus);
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

    private void createOpportunityInAppNotification(
            CollaborationEmailEventType eventType, User recipient, User actor,
            UUID opportunityId, UUID applicationId, UUID invitationId,
            String opportunityTitle, String roleName, String eventStatus
    ) {
        String type = eventType == CollaborationEmailEventType.APPLICATION_RECEIVED
                ? "APPLICATION_SUBMITTED" : eventType.name();
        String title;
        String body;
        String resourceType;
        UUID resourceId;
        switch (eventType) {
            case APPLICATION_RECEIVED -> {
                title = "New opportunity application";
                body = actor.getUsername() + " applied for " + roleName + " in " + opportunityTitle + ".";
                resourceType = "APPLICATION";
                resourceId = applicationId;
            }
            case APPLICATION_STATUS_CHANGED -> {
                title = "Application status updated";
                body = actor.getUsername() + " changed your " + roleName + " application to " + readable(eventStatus) + " in " + opportunityTitle + ".";
                resourceType = "APPLICATION";
                resourceId = applicationId;
            }
            case APPLICATION_WITHDRAWN -> {
                title = "An application was withdrawn";
                body = actor.getUsername() + " withdrew an application for " + roleName + " in " + opportunityTitle + ".";
                resourceType = "APPLICATION";
                resourceId = applicationId;
            }
            case OPPORTUNITY_INVITATION_RECEIVED -> {
                title = "You have a research opportunity invitation";
                body = actor.getUsername() + " invited you to join " + opportunityTitle + " as " + roleName + ".";
                resourceType = "OPPORTUNITY_INVITATION";
                resourceId = invitationId;
            }
            case OPPORTUNITY_INVITATION_DECIDED -> {
                title = "Opportunity invitation decision";
                body = actor.getUsername() + " " + readable(eventStatus).toLowerCase() + " your invitation for " + opportunityTitle + ".";
                resourceType = "OPPORTUNITY_INVITATION";
                resourceId = invitationId;
            }
            case OPPORTUNITY_INVITATION_CANCELLED -> {
                title = "Opportunity invitation cancelled";
                body = actor.getUsername() + " cancelled your invitation for " + opportunityTitle + ".";
                resourceType = "OPPORTUNITY_INVITATION";
                resourceId = invitationId;
            }
            default -> throw new IllegalArgumentException("Unsupported opportunity notification event: " + eventType);
        }
        inAppNotificationService.createNotification(recipient, actor, type, title, body, resourceType, resourceId);
    }

    private void createNotificationForProjectInvitation(
            CollaborationEmailEventType eventType, User recipient, User actor,
            ResearchProjectInvitation invitation, String eventStatus
    ) {
        String projectTitle = invitation.getProject().getTitle();
        String title;
        String body;
        switch (eventType) {
            case PROJECT_INVITATION_RECEIVED -> {
                title = "Project team invitation received";
                body = actor.getUsername() + " invited you to join " + projectTitle + ".";
            }
            case PROJECT_INVITATION_DECIDED -> {
                title = "Project invitation decision";
                body = actor.getUsername() + " " + readable(eventStatus).toLowerCase() + " your invitation to " + projectTitle + ".";
            }
            case PROJECT_INVITATION_CANCELLED -> {
                title = "Project invitation cancelled";
                body = actor.getUsername() + " cancelled your invitation to " + projectTitle + ".";
            }
            default -> throw new IllegalArgumentException("Unsupported Project invitation event: " + eventType);
        }
        inAppNotificationService.createNotification(recipient, actor, eventType.name(), title, body,
                "PROJECT_INVITATION", invitation.getId());
    }

    private void createProjectInAppNotification(
            CollaborationEmailEventType eventType, User recipient, User actor,
            com.researchconnect.entity.ResearchProject project, String relatedRecordType,
            UUID relatedRecordId, String relatedRecordTitle, String eventStatus, String detail
    ) {
        String action = readable(eventType.name().replace("PROJECT_", "").replace('_', ' '));
        String title = "Project update: " + action;
        StringBuilder body = new StringBuilder(actor.getUsername())
                .append(" ").append(action.toLowerCase()).append(" on ")
                .append(relatedRecordTitle).append(" in ").append(project.getTitle())
                .append(" ( ").append(readable(eventStatus)).append(" ).");
        if (detail != null && !detail.isBlank()) body.append(" ").append(detail.strip());
        inAppNotificationService.createNotification(recipient, actor, eventType.name(), title,
                body.toString(), relatedRecordType, relatedRecordId);
    }

    private String readable(String value) {
        if (value == null) return "updated";
        return value.replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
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
