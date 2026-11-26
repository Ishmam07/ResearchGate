package com.researchconnect.service.impl;

import com.researchconnect.entity.AffiliationVerificationDocument;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.AffiliationVerificationDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrivateVerificationDocumentRetentionServiceImplTest {

    private static final Instant NOW =
            Instant.parse("2026-11-26T18:00:00Z");

    @Mock
    private AffiliationVerificationDocumentRepository documentRepository;

    @Mock
    private PrivateVerificationDocumentStorageService storageService;

    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(NOW, ZoneOffset.UTC);
    }

    @Test
    void deletesApprovedImageAfterThirtyDayRetentionAndKeepsMetadata() {

        AffiliationVerificationDocument document =
                createDocument(
                        VerificationStatus.VERIFIED,
                        NOW.minusSeconds(31L * 24 * 60 * 60)
                );

        when(documentRepository.findReviewedDocumentsDueForDeletion(
                eq(NOW.minusSeconds(30L * 24 * 60 * 60)),
                eq(NOW.minusSeconds(6L * 60 * 60)),
                eq(PageRequest.of(0, 100))
        )).thenReturn(List.of(document));

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(true, 30, 100);

        int deletedCount = service.deleteExpiredReviewedDocuments();

        assertEquals(1, deletedCount);
        assertEquals(NOW, document.getDeletedAt());

        verify(storageService).delete(
                document.getStorageKey(),
                document.getContentType()
        );
        verify(documentRepository).save(document);
    }

    @Test
    void deletesRejectedImageAfterRetentionPeriod() {

        AffiliationVerificationDocument document =
                createDocument(
                        VerificationStatus.REJECTED,
                        NOW.minusSeconds(30L * 24 * 60 * 60)
                );

        when(documentRepository.findReviewedDocumentsDueForDeletion(
                any(Instant.class),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(document));

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(true, 30, 100);

        assertEquals(1, service.deleteExpiredReviewedDocuments());
        assertEquals(NOW, document.getDeletedAt());

        verify(storageService).delete(
                document.getStorageKey(),
                document.getContentType()
        );
    }

    @Test
    void doesNotDeletePendingOrUnreviewedDocumentEvenIfRepositoryReturnsIt() {

        AffiliationVerificationDocument pendingDocument =
                createDocument(
                        VerificationStatus.PENDING,
                        NOW.minusSeconds(90L * 24 * 60 * 60)
                );

        AffiliationVerificationDocument unreviewedDocument =
                createDocument(
                        VerificationStatus.VERIFIED,
                        null
                );

        when(documentRepository.findReviewedDocumentsDueForDeletion(
                any(Instant.class),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(pendingDocument, unreviewedDocument));

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(true, 30, 100);

        assertEquals(0, service.deleteExpiredReviewedDocuments());

        verify(storageService, never()).delete(any(UUID.class), any(String.class));
        verify(documentRepository, never()).save(any());
        assertNull(pendingDocument.getDeletedAt());
        assertNull(unreviewedDocument.getDeletedAt());
    }

    @Test
    void doesNotDeleteRecentlyReviewedOrAlreadyDeletedImages() {

        AffiliationVerificationDocument recentDocument =
                createDocument(
                        VerificationStatus.VERIFIED,
                        NOW.minusSeconds(29L * 24 * 60 * 60)
                );

        AffiliationVerificationDocument alreadyDeletedDocument =
                createDocument(
                        VerificationStatus.REJECTED,
                        NOW.minusSeconds(60L * 24 * 60 * 60)
                );
        alreadyDeletedDocument.setDeletedAt(
                NOW.minusSeconds(1L * 24 * 60 * 60)
        );

        when(documentRepository.findReviewedDocumentsDueForDeletion(
                any(Instant.class),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(recentDocument, alreadyDeletedDocument));

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(true, 30, 100);

        assertEquals(0, service.deleteExpiredReviewedDocuments());

        verify(storageService, never()).delete(any(UUID.class), any(String.class));
        verify(documentRepository, never()).save(any());
        assertNull(recentDocument.getDeletedAt());
    }

    @Test
    void doesNotMarkMetadataDeletedWhenPhysicalDeletionFails() {

        AffiliationVerificationDocument document =
                createDocument(
                        VerificationStatus.VERIFIED,
                        NOW.minusSeconds(45L * 24 * 60 * 60)
                );

        when(documentRepository.findReviewedDocumentsDueForDeletion(
                any(Instant.class),
                any(Instant.class),
                any(PageRequest.class)
        )).thenReturn(List.of(document));

        org.mockito.Mockito.doThrow(
                new IllegalStateException("Storage unavailable")
        ).when(storageService).delete(
                document.getStorageKey(),
                document.getContentType()
        );

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(true, 30, 100);

        assertEquals(0, service.deleteExpiredReviewedDocuments());
        assertNull(document.getDeletedAt());

        assertEquals(NOW, document.getDeletionAttemptedAt());
        verify(documentRepository).save(document);
    }

    @Test
    void disabledRetentionDoesNotQueryOrDeleteDocuments() {

        PrivateVerificationDocumentRetentionServiceImpl service =
                createService(false, 30, 100);

        assertEquals(0, service.deleteExpiredReviewedDocuments());

        verify(documentRepository, never()).findReviewedDocumentsDueForDeletion(
                any(Instant.class),
                any(Instant.class),
                any(PageRequest.class)
        );
        verify(storageService, never()).delete(any(UUID.class), any(String.class));
    }

    @Test
    void rejectsUnsafeRetentionConfiguration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> createService(true, 0, 100)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> createService(true, 30, 1001)
        );
    }

    private PrivateVerificationDocumentRetentionServiceImpl createService(
            boolean enabled,
            long retentionDays,
            int batchSize
    ) {
        return new PrivateVerificationDocumentRetentionServiceImpl(
                documentRepository,
                storageService,
                clock,
                retentionDays,
                batchSize,
                6,
                enabled
        );
    }

    private AffiliationVerificationDocument createDocument(
            VerificationStatus status,
            Instant reviewedAt
    ) {

        VerificationRecord record = new VerificationRecord();
        record.setStatus(status);
        record.setReviewedAt(reviewedAt);

        AffiliationVerificationDocument document =
                new AffiliationVerificationDocument();
        document.setId(UUID.randomUUID());
        document.setVerificationRecord(record);
        document.setStorageKey(UUID.randomUUID());
        document.setContentType("image/jpeg");
        document.setFileSizeBytes(1024);
        document.setSha256Hex("a".repeat(64));

        return document;
    }
}
