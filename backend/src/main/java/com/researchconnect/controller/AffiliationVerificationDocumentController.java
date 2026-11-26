package com.researchconnect.controller;

import com.researchconnect.dto.AffiliationVerificationDocumentUploadResponse;
import com.researchconnect.service.AffiliationVerificationDocumentUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profiles/me/affiliations")
@RequiredArgsConstructor
public class AffiliationVerificationDocumentController {

    private final AffiliationVerificationDocumentUploadService uploadService;

    @PostMapping(
            value = "/{affiliationId}/verification-document",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<AffiliationVerificationDocumentUploadResponse> uploadVerificationDocument(
            @AuthenticationPrincipal(expression = "userId") UUID authenticatedUserId,
            @PathVariable UUID affiliationId,
            @RequestParam("file") MultipartFile file
    ) {
        AffiliationVerificationDocumentUploadResponse response =
                uploadService.uploadDocument(authenticatedUserId, affiliationId, file);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }
}
