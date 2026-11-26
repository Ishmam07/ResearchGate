package com.researchconnect.service.impl;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationEmailOutbox;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.NotificationDeliveryStatus;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationEmailOutboxRepository;
import com.researchconnect.service.AffiliationVerificationEmailNotificationService;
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
public class AffiliationVerificationEmailNotificationServiceImpl
        implements AffiliationVerificationEmailNotificationService {

    private static final Logger log = LoggerFactory.getLogger(
            AffiliationVerificationEmailNotificationServiceImpl.class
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

    private final AffiliationVerificationEmailOutboxRepository outboxRepository;
    private final NotificationEmailService emailService;
    private final Clock clock;

    public AffiliationVerificationEmailNotificationServiceImpl(
            AffiliationVerificationEmailOutboxRepository outboxRepository,
            NotificationEmailService emailService,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.emailService = emailService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void queueDecisionNotification(
            VerificationRecord verificationRecord,
            Affiliation affiliation
    ) {
        if (verificationRecord == null
                || affiliation == null
                || verificationRecord.getId() == null
                || verificationRecord.getUser() == null
                || verificationRecord.getAffiliation() == null
                || !verificationRecord.getAffiliation().getId().equals(affiliation.getId())
                || (verificationRecord.getStatus() != VerificationStatus.VERIFIED
                    && verificationRecord.getStatus() != VerificationStatus.REJECTED)
                || verificationRecord.getReviewedAt() == null
                || verificationRecord.getDecisionReason() == null
                || verificationRecord.getDecisionReason().isBlank()) {
            throw new IllegalArgumentException(
                    "A finalized affiliation verification record is required for notification."
            );
        }

        if (!verificationRecord.getUser().getId().equals(affiliation.getUser().getId())) {
            throw new IllegalArgumentException(
                    "Verification record and affiliation owners do not match."
            );
        }

        AffiliationVerificationEmailOutbox notification =
                new AffiliationVerificationEmailOutbox();

        notification.setVerificationRecord(verificationRecord);
        notification.setRecipientEmail(verificationRecord.getUser().getEmail());
        notification.setRecipientUsername(verificationRecord.getUser().getUsername());
        notification.setInstitutionName(affiliation.getInstitutionName());
        notification.setAffiliationType(affiliation.getAffiliationType());
        notification.setVerificationStatus(verificationRecord.getStatus());
        notification.setDecisionReason(verificationRecord.getDecisionReason());
        notification.setReviewedAt(verificationRecord.getReviewedAt());
        notification.setDeliveryStatus(NotificationDeliveryStatus.PENDING);
        notification.setAttemptCount(0);
        notification.setNextAttemptAt(clock.instant());

        // This outbox insert joins the Admin decision transaction. If the
        // verification decision rolls back, its email notification rolls back too.
        outboxRepository.save(notification);
    }

    @Override
    @Transactional
    public void dispatchNotification(UUID notificationId) {
        if (notificationId == null) {
            return;
        }

        AffiliationVerificationEmailOutbox notification =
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
            emailService.sendAffiliationVerificationDecisionEmail(
                    notification.getRecipientEmail(),
                    notification.getRecipientUsername(),
                    notification.getInstitutionName(),
                    notification.getAffiliationType(),
                    notification.getVerificationStatus(),
                    notification.getDecisionReason(),
                    notification.getReviewedAt()
            );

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
                        "Affiliation verification notification {} reached the maximum delivery attempts.",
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
            throw new IllegalArgumentException(
                    "Notification retention cutoff is required."
            );
        }

        return outboxRepository.deleteTerminalNotificationsCreatedBefore(
                createdBefore
        );
    }
}
