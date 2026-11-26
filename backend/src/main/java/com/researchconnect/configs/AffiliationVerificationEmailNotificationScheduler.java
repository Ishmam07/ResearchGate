package com.researchconnect.configs;

import com.researchconnect.repository.AffiliationVerificationEmailOutboxRepository;
import com.researchconnect.service.AffiliationVerificationEmailNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        prefix = "researchconnect.notifications",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class AffiliationVerificationEmailNotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(
            AffiliationVerificationEmailNotificationScheduler.class
    );

    private static final int BATCH_SIZE = 20;
    private static final int RETENTION_DAYS = 90;

    private final AffiliationVerificationEmailOutboxRepository outboxRepository;
    private final AffiliationVerificationEmailNotificationService notificationService;
    private final Clock clock;

    public AffiliationVerificationEmailNotificationScheduler(
            AffiliationVerificationEmailOutboxRepository outboxRepository,
            AffiliationVerificationEmailNotificationService notificationService,
            Clock clock
    ) {
        this.outboxRepository = outboxRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    @Scheduled(
            fixedDelayString = "${researchconnect.notifications.dispatch-interval:PT1M}",
            initialDelayString = "${researchconnect.notifications.initial-delay:PT15S}"
    )
    public void dispatchDueNotifications() {
        var dueIds = outboxRepository.findDueNotificationIds(
                clock.instant(),
                PageRequest.of(0, BATCH_SIZE)
        );

        for (UUID notificationId : dueIds) {
            try {
                notificationService.dispatchNotification(notificationId);
            } catch (RuntimeException exception) {
                // Do not include recipient email, message body, or SMTP details in logs.
                log.error(
                        "Unable to process affiliation verification notification {}.",
                        notificationId,
                        exception
                );
            }
        }
    }

    @Scheduled(
            fixedDelayString = "${researchconnect.notifications.purge-interval:PT24H}",
            initialDelayString = "${researchconnect.notifications.purge-initial-delay:PT24H}"
    )
    public void purgeOldTerminalNotifications() {
        try {
            int deleted = notificationService.purgeTerminalNotifications(
                    clock.instant().minus(Duration.ofDays(RETENTION_DAYS))
            );

            if (deleted > 0) {
                log.info(
                        "Purged {} terminal affiliation verification email notification records.",
                        deleted
                );
            }
        } catch (RuntimeException exception) {
            log.error(
                    "Unable to purge old affiliation verification email notification records.",
                    exception
            );
        }
    }
}
