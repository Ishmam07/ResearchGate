
package com.researchconnect.service;

import com.researchconnect.dto.AffiliationVerificationDocumentUploadResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface AffiliationVerificationDocumentUploadService {

    AffiliationVerificationDocumentUploadResponse uploadDocument(
            UUID authenticatedUserId,
            UUID affiliationId,
            MultipartFile file
    );
}
