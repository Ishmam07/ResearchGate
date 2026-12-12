package com.researchconnect.service.impl;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationEmailOutboxRepository;
import com.researchconnect.service.InAppNotificationService;
import com.researchconnect.service.NotificationEmailService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AffiliationInAppDeliveryTest {

    @Test
    void affiliationDecisionCreatesEmailOutboxAndPrivateInAppNotification() {
        AffiliationVerificationEmailOutboxRepository outboxRepository =
                mock(AffiliationVerificationEmailOutboxRepository.class);
        InAppNotificationService inAppNotificationService = mock(InAppNotificationService.class);
        AffiliationVerificationEmailNotificationServiceImpl service =
                new AffiliationVerificationEmailNotificationServiceImpl(
                        outboxRepository,
                        mock(NotificationEmailService.class),
                        Clock.fixed(Instant.parse("2026-12-12T00:00:00Z"), ZoneOffset.UTC),
                        inAppNotificationService
                );

        UUID userId = UUID.randomUUID();
        UUID affiliationId = UUID.randomUUID();
        UUID verificationId = UUID.randomUUID();
        User researcher = user(userId, "researcher_07");
        User reviewer = user(UUID.randomUUID(), "admin_01");
        Affiliation affiliation = new Affiliation();
        affiliation.setId(affiliationId);
        affiliation.setUser(researcher);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setAffiliationType(AffiliationType.STUDENT);
        VerificationRecord record = new VerificationRecord();
        record.setId(verificationId);
        record.setUser(researcher);
        record.setAffiliation(affiliation);
        record.setReviewer(reviewer);
        record.setStatus(VerificationStatus.VERIFIED);
        record.setReviewedAt(Instant.parse("2026-12-12T00:00:00Z"));
        record.setDecisionReason("Student identity and current affiliation verified.");

        service.queueDecisionNotification(record, affiliation);

        verify(outboxRepository).save(any());
        verify(inAppNotificationService).createNotification(
                eq(researcher), eq(reviewer), eq("AFFILIATION_VERIFICATION_DECIDED"),
                eq("Affiliation verification approved"), any(),
                eq("AFFILIATION_VERIFICATION"), eq(verificationId)
        );
    }

    private User user(UUID id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEmail(username + "@diu.edu.bd");
        return user;
    }
}
