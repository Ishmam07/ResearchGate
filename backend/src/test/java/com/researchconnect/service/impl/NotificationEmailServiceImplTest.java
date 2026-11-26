package com.researchconnect.service.impl;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class NotificationEmailServiceImplTest {

    @Test
    void approvedDecisionEmailContainsVerifiedStatusAndReviewDetails() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService =
                new NotificationEmailServiceImpl(
                        provider,
                        "no-reply@researchconnect.test"
                );

        Instant reviewedAt = Instant.parse("2026-11-26T16:37:12Z");
        String reason = "The submitted DIU ID card details were verified.";

        emailService.sendAffiliationVerificationDecisionEmail(
                "student@diu.edu.bd",
                "student_07",
                "Daffodil International University",
                AffiliationType.STUDENT,
                VerificationStatus.VERIFIED,
                reason,
                reviewedAt
        );

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage message = messageCaptor.getValue();

        assertEquals("student@diu.edu.bd", message.getTo()[0]);
        assertEquals("no-reply@researchconnect.test", message.getFrom());
        assertTrue(message.getSubject().toLowerCase().contains("approved"));
        assertTrue(message.getText().contains("Status: APPROVED"));
        assertTrue(message.getText().contains("Daffodil International University"));
        assertTrue(message.getText().contains(reason));
        assertTrue(message.getText().contains(reviewedAt.toString()));
    }

    @Test
    void rejectedDecisionEmailExplainsResubmissionAndIncludesAdminReason() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(mailSender);

        NotificationEmailServiceImpl emailService =
                new NotificationEmailServiceImpl(
                        provider,
                        "no-reply@researchconnect.test"
                );

        String reason = "The submitted ID-card image is blurry and unreadable.";

        emailService.sendAffiliationVerificationDecisionEmail(
                "student@diu.edu.bd",
                "student_07",
                "Daffodil International University",
                AffiliationType.STUDENT,
                VerificationStatus.REJECTED,
                reason,
                Instant.parse("2026-11-26T16:37:12Z")
        );

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender).send(messageCaptor.capture());

        SimpleMailMessage message = messageCaptor.getValue();

        assertTrue(message.getSubject().toLowerCase().contains("rejected"));
        assertTrue(message.getText().contains("Status: REJECTED"));
        assertTrue(message.getText().contains(reason));
        assertTrue(message.getText().contains("resubmission is available"));
    }
}
