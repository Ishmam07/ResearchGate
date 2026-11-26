
package com.researchconnect.dto;

import com.researchconnect.enums.VerificationStatus;

import java.time.Instant;
import java.util.UUID;

public record AffiliationVerificationDocumentUploadResponse(

        UUID affiliationId,

        UUID verificationRecordId,

        UUID documentId,

        String contentType,

        long fileSizeBytes,

        VerificationStatus verificationStatus,

        Instant uploadedAt

) {
}
