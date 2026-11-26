package com.researchconnect.service.impl;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.service.NotificationEmailService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class NotificationEmailServiceImpl implements NotificationEmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String fromAddress;

    public NotificationEmailServiceImpl(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${researchgate.mail.from:}") String fromAddress
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.fromAddress = fromAddress;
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
