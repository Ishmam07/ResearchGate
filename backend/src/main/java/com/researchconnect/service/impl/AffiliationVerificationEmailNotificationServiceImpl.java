package com.researchconnect.service.impl;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.AffiliationVerificationEmailOutbox;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.NotificationDeliveryStatus;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationEmailOutboxRepository;
import com.researchconnect.service.AffiliationVerificationEmailNotificationService;
import com.researchconnect.service.NotificationEmailService;
import com.researchconnect.service.InAppNotificationService;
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
    private final InAppNotificationService inAppNotificationService;

    public AffiliationVerificationEmailNotificationServiceImpl(
            AffiliationVerificationEmailOutboxRepository outboxRepository,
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

        // Persist both delivery channels in the Admin decision transaction.
        // Email delivery remains asynchronous; the in-app item is immediately
        // available after commit and is not coupled to SMTP success.
        outboxRepository.save(notification);
        boolean approved = verificationRecord.getStatus() == VerificationStatus.VERIFIED;
        String status = approved ? "approved" : "rejected";
        inAppNotificationService.createNotification(
                verificationRecord.getUser(),
                verificationRecord.getReviewer(),
                "AFFILIATION_VERIFICATION_DECIDED",
                "Affiliation verification " + status,
                "Your " + affiliation.getAffiliationType().name().toLowerCase().replace('_', ' ')
                        + " affiliation with " + affiliation.getInstitutionName() + " was " + status
                        + ". Review note: " + verificationRecord.getDecisionReason(),
                "AFFILIATION_VERIFICATION",
                verificationRecord.getId()
        );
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
