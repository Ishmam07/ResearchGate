package com.researchconnect.service.impl;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.CollaborationEmailEventType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.service.NotificationEmailService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class NotificationEmailServiceImpl implements NotificationEmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;

    @Value("${researchgate.frontend.base-url:}")
    private String frontendBaseUrl = "";

    public NotificationEmailServiceImpl(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${researchgate.mail.from:}") String fromAddress
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendCollaborationEventEmail(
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
    ) {
        validateCollaborationParameters(
                eventType,
                recipientEmail,
                recipientUsername,
                actorUsername,
                opportunityTitle,
                opportunityRoleName,
                eventStatus,
                opportunityId,
                applicationId,
                invitationId
        );

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException("SMTP mail delivery is not configured.");
        }

        String subject;
        String body;
        String actionPath;

        switch (eventType) {
            case APPLICATION_RECEIVED -> {
                subject = "ResearchGate - New application received";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " has applied to your research opportunity.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Requested role: " + opportunityRoleName + "\n"
                        + "Application ID: " + applicationId + "\n\n"
                        + "Sign in to ResearchGate to review the application.\n";
                actionPath = "/opportunities/" + opportunityId + "/applications";
            }
            case APPLICATION_STATUS_CHANGED -> {
                requireEventStatus(eventStatus, "application status");
                String statusLabel = readableStatus(eventStatus);
                subject = "ResearchGate - Your application status changed to " + statusLabel;
                body = "Hello " + recipientUsername + ",\n\n"
                        + "The opportunity creator " + actorUsername
                        + " updated your application.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Role: " + opportunityRoleName + "\n"
                        + "New application status: " + statusLabel + "\n"
                        + "Application ID: " + applicationId + "\n\n"
                        + "Sign in to ResearchGate to view the application details.\n";
                actionPath = "/my-applications/" + applicationId;
            }
            case APPLICATION_WITHDRAWN -> {
                subject = "ResearchGate - An opportunity application was withdrawn";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " withdrew an application to your opportunity.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Role: " + opportunityRoleName + "\n"
                        + "Application ID: " + applicationId + "\n\n"
                        + "Sign in to ResearchGate to review your applications.\n";
                actionPath = "/opportunities/" + opportunityId + "/applications";
            }
            case OPPORTUNITY_INVITATION_RECEIVED -> {
                subject = "ResearchGate - You have been invited to a research opportunity";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " invited you to join a research team.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Invited role: " + opportunityRoleName + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to review the full opportunity details and accept or reject the invitation.\n";
                actionPath = "/invitations/" + invitationId;
            }
            case OPPORTUNITY_INVITATION_DECIDED -> {
                requireEventStatus(eventStatus, "invitation decision");
                String decision = readableStatus(eventStatus);
                subject = "ResearchGate - Your research invitation was " + decision.toLowerCase(Locale.ROOT);
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " responded to your research opportunity invitation.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Role: " + opportunityRoleName + "\n"
                        + "Invitation decision: " + decision + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to view the invitation.\n";
                actionPath = "/opportunities/" + opportunityId + "/invitations";
            }
            case OPPORTUNITY_INVITATION_CANCELLED -> {
                subject = "ResearchGate - A research opportunity invitation was cancelled";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " cancelled the invitation to join a research team.\n\n"
                        + "Opportunity: " + opportunityTitle + "\n"
                        + "Role: " + opportunityRoleName + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to view your invitation history.\n";
                actionPath = "/invitations/" + invitationId;
            }
            default -> throw new IllegalArgumentException("Unsupported collaboration email event.");
        }

        String actionUrl = buildFrontendUrl(actionPath);
        if (!actionUrl.isBlank()) {
            body += "\nOpen ResearchGate: " + actionUrl + "\n";
        }

        body += "\nThis is an automated notification. Please do not reply to this email.\n\nResearchGate Team";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress.trim());
        message.setTo(recipientEmail.trim());
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new IllegalStateException(
                    "Collaboration notification delivery failed.",
                    exception
            );
        }
    }

    @Override
    public void sendProjectInvitationEmail(
            CollaborationEmailEventType eventType,
            String recipientEmail,
            String recipientUsername,
            String actorUsername,
            String projectTitle,
            String eventStatus,
            UUID projectId,
            UUID invitationId
    ) {
        if (eventType == null || !eventType.name().startsWith("PROJECT_INVITATION_")
                || recipientEmail == null || recipientEmail.isBlank()
                || recipientUsername == null || recipientUsername.isBlank()
                || actorUsername == null || actorUsername.isBlank()
                || projectTitle == null || projectTitle.isBlank()
                || projectId == null || invitationId == null) {
            throw new IllegalArgumentException("Invalid Project invitation notification data.");
        }

        String subject;
        String body;
        String actionPath;
        switch (eventType) {
            case PROJECT_INVITATION_RECEIVED -> {
                if (eventStatus != null) throw new IllegalArgumentException("A received event cannot have a decision status.");
                subject = "ResearchGate - Project team invitation received";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " invited you to join a Research Project team.\n\n"
                        + "Project: " + projectTitle + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to review and accept or reject the invitation.\n";
                actionPath = "/project-invitations";
            }
            case PROJECT_INVITATION_DECIDED -> {
                if (eventStatus == null
                        || !java.util.Set.of("ACCEPTED", "REJECTED").contains(eventStatus)) {
                    throw new IllegalArgumentException("Unsupported Project invitation decision.");
                }
                String decision = readableStatus(eventStatus);
                subject = "ResearchGate - Project team invitation was " + decision.toLowerCase(Locale.ROOT);
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " responded to your Project team invitation.\n\n"
                        + "Project: " + projectTitle + "\n"
                        + "Decision: " + decision + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to view the Project team.\n";
                actionPath = "/projects/" + projectId + "/team";
            }
            case PROJECT_INVITATION_CANCELLED -> {
                if (!"CANCELLED".equals(eventStatus)) throw new IllegalArgumentException("A cancelled invitation must use CANCELLED status.");
                subject = "ResearchGate - Project team invitation cancelled";
                body = "Hello " + recipientUsername + ",\n\n"
                        + actorUsername + " cancelled the invitation to join a Project team.\n\n"
                        + "Project: " + projectTitle + "\n"
                        + "Invitation ID: " + invitationId + "\n\n"
                        + "Sign in to ResearchGate to view your invitation history.\n";
                actionPath = "/project-invitations";
            }
            default -> throw new IllegalArgumentException("Unsupported Project invitation email event.");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException("SMTP mail delivery is not configured.");
        }
        String actionUrl = buildFrontendUrl(actionPath);
        if (!actionUrl.isBlank()) body += "\nOpen ResearchGate: " + actionUrl + "\n";
        body += "\nThis is an automated notification. Please do not reply to this email.\n\nResearchGate Team";
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress.trim());
        message.setTo(recipientEmail.trim());
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new IllegalStateException("Project invitation notification delivery failed.", exception);
        }
    }

    private void validateCollaborationParameters(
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
    ) {
        if (eventType == null
                || recipientEmail == null || recipientEmail.isBlank()
                || recipientUsername == null || recipientUsername.isBlank()
                || actorUsername == null || actorUsername.isBlank()
                || opportunityTitle == null || opportunityTitle.isBlank()
                || opportunityRoleName == null || opportunityRoleName.isBlank()
                || opportunityId == null) {
            throw new IllegalArgumentException("Invalid collaboration notification data.");
        }

        boolean applicationEvent = switch (eventType) {
            case APPLICATION_RECEIVED, APPLICATION_STATUS_CHANGED, APPLICATION_WITHDRAWN -> true;
            case OPPORTUNITY_INVITATION_RECEIVED, OPPORTUNITY_INVITATION_DECIDED,
                 OPPORTUNITY_INVITATION_CANCELLED, PROJECT_INVITATION_RECEIVED,
                 PROJECT_INVITATION_DECIDED, PROJECT_INVITATION_CANCELLED -> false;
            default -> false;
        };
        if (applicationEvent != (applicationId != null)
                || applicationEvent == (invitationId != null)) {
            throw new IllegalArgumentException("The notification reference does not match its event type.");
        }

        switch (eventType) {
            case APPLICATION_RECEIVED, OPPORTUNITY_INVITATION_RECEIVED -> {
                if (eventStatus != null) {
                    throw new IllegalArgumentException("A received event cannot have a decision status.");
                }
            }
            case APPLICATION_STATUS_CHANGED -> {
                if (eventStatus == null
                        || !java.util.Set.of("UNDER_REVIEW", "ACCEPTED", "REJECTED").contains(eventStatus)) {
                    throw new IllegalArgumentException("Unsupported application status notification.");
                }
            }
            case APPLICATION_WITHDRAWN -> {
                if (!"WITHDRAWN".equals(eventStatus)) {
                    throw new IllegalArgumentException("An application withdrawal must use WITHDRAWN status.");
                }
            }
            case OPPORTUNITY_INVITATION_DECIDED -> {
                if (eventStatus == null
                        || !java.util.Set.of("ACCEPTED", "REJECTED").contains(eventStatus)) {
                    throw new IllegalArgumentException("Unsupported invitation decision notification.");
                }
            }
            case OPPORTUNITY_INVITATION_CANCELLED -> {
                if (!"CANCELLED".equals(eventStatus)) {
                    throw new IllegalArgumentException("An invitation cancellation must use CANCELLED status.");
                }
            }
            case PROJECT_INVITATION_RECEIVED -> {
                if (eventStatus != null) throw new IllegalArgumentException("A received event cannot have a decision status.");
            }
            case PROJECT_INVITATION_DECIDED -> {
                if (eventStatus == null || !java.util.Set.of("ACCEPTED", "REJECTED").contains(eventStatus)) {
                    throw new IllegalArgumentException("Unsupported Project invitation status notification.");
                }
            }
            case PROJECT_INVITATION_CANCELLED -> {
                if (!"CANCELLED".equals(eventStatus)) throw new IllegalArgumentException("A Project invitation cancellation must use CANCELLED status.");
            }
            default -> throw new IllegalArgumentException("Project team update events use the Project update email method.");
        }
    }

    private void requireEventStatus(String eventStatus, String label) {
        if (eventStatus == null || eventStatus.isBlank()) {
            throw new IllegalArgumentException("A " + label + " is required.");
        }
    }

    private String readableStatus(String value) {
        return value.trim().replace('_', ' ');
    }

    private String buildFrontendUrl(String path) {
        if (frontendBaseUrl == null || frontendBaseUrl.isBlank()) {
            return "";
        }

        String base = frontendBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (!(base.startsWith("https://") || base.startsWith("http://"))) {
            return "";
        }
        return base + path;
    }

    @Override
    public void sendProjectCollaborationUpdateEmail(
            CollaborationEmailEventType eventType,
            String recipientEmail,
            String recipientUsername,
            String actorUsername,
            String projectTitle,
            String relatedRecordType,
            String relatedRecordTitle,
            String eventStatus,
            UUID projectId,
            UUID relatedRecordId
    ) {
        if (eventType == null || !eventType.name().startsWith("PROJECT_")
                || eventType.name().startsWith("PROJECT_INVITATION_")
                || recipientEmail == null || recipientEmail.isBlank()
                || recipientUsername == null || recipientUsername.isBlank()
                || actorUsername == null || actorUsername.isBlank()
                || projectTitle == null || projectTitle.isBlank()
                || relatedRecordType == null || relatedRecordType.isBlank()
                || relatedRecordTitle == null || relatedRecordTitle.isBlank()
                || eventStatus == null || projectId == null || relatedRecordId == null) {
            throw new IllegalArgumentException("Invalid Project collaboration update email data.");
        }
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException("SMTP mail delivery is not configured.");
        }
        String action = readableStatus(eventType.name().replace("PROJECT_", "").replace('_', ' '));
        String subject = "ResearchGate - Project update: " + action;
        String body = "Hello " + recipientUsername + ",\n\n"
                + actorUsername + " has a Project team update for you.\n"
                + "Action: " + action + "\n\n"
                + "Project: " + projectTitle + "\n"
                + "Item type: " + relatedRecordType + "\n"
                + "Item: " + relatedRecordTitle + "\n"
                + "Update: " + readableStatus(eventStatus) + "\n"
                + "Reference: " + relatedRecordId + "\n\n"
                + "Sign in to ResearchGate to review the latest Project activity.\n";
        String actionUrl = buildFrontendUrl("/projects/" + projectId + "/team");
        if (!actionUrl.isBlank()) body += "\nOpen ResearchGate: " + actionUrl + "\n";
        body += "\nThis is an automated notification. Please do not reply to this email.\n\nResearchGate Team";
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress.trim());
        message.setTo(recipientEmail.trim());
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new IllegalStateException("Project collaboration update email delivery failed.", exception);
        }
    }

    @Override
    public void sendAffiliationVerificationDecisionEmail(
            String recipientEmail,
            String username,
            String institutionName,
            AffiliationType affiliationType,
            VerificationStatus verificationStatus,
            String decisionReason,
            Instant reviewedAt
    ) {
        validateParameters(
                recipientEmail,
                username,
                institutionName,
                affiliationType,
                verificationStatus,
                decisionReason,
                reviewedAt
        );

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender == null || fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalStateException(
                    "SMTP mail delivery is not configured."
            );
        }

        boolean approved = verificationStatus == VerificationStatus.VERIFIED;
        String decisionLabel = approved ? "APPROVED" : "REJECTED";
        String subject = "ResearchConnect - Affiliation verification "
                + (approved ? "approved" : "rejected");

        String body =
                "Hello " + username + ",\n\n"
                + "Your affiliation verification request has been reviewed.\n\n"
                + "Institution: " + institutionName + "\n"
                + "Affiliation type: " + affiliationType.name() + "\n"
                + "Status: " + decisionLabel + "\n"
                + "Reviewed at (UTC): " + reviewedAt + "\n\n"
                + "Admin's note: " + decisionReason + "\n\n"
                + (approved
                    ? "Your affiliation is now marked as verified in ResearchConnect.\n\n"
                    : "Please sign in to ResearchConnect to review the decision. If resubmission is available for your affiliation, you may submit a clearer or corrected image.\n\n")
                + "This is an automated notification. Please do not reply to this email.\n\n"
                + "ResearchConnect Team";

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress.trim());
        message.setTo(recipientEmail.trim());
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (MailException exception) {
            throw new IllegalStateException(
                    "Affiliation verification notification delivery failed.",
                    exception
            );
        }
    }

    private void validateParameters(
            String recipientEmail,
            String username,
            String institutionName,
            AffiliationType affiliationType,
            VerificationStatus verificationStatus,
            String decisionReason,
            Instant reviewedAt
    ) {
        if (recipientEmail == null || recipientEmail.isBlank()
                || username == null || username.isBlank()
                || institutionName == null || institutionName.isBlank()
                || affiliationType == null
                || (verificationStatus != VerificationStatus.VERIFIED
                    && verificationStatus != VerificationStatus.REJECTED)
                || decisionReason == null || decisionReason.isBlank()
                || reviewedAt == null) {
            throw new IllegalArgumentException(
                    "Invalid affiliation verification notification data."
            );
        }
    }
}
