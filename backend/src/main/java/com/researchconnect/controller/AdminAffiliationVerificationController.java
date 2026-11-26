package com.researchconnect.controller;

import com.researchconnect.dto.AdminAffiliationVerificationAuditHistoryResponse;
import com.researchconnect.dto.AdminAffiliationVerificationDecisionRequest;
import com.researchconnect.dto.AdminAffiliationVerificationDecisionResponse;
import com.researchconnect.dto.AdminAffiliationVerificationQueueResponse;
import com.researchconnect.dto.PrivateVerificationDocumentContent;
import com.researchconnect.service.AdminAffiliationVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/affiliation-verifications")
@RequiredArgsConstructor
public class AdminAffiliationVerificationController {

    private final AdminAffiliationVerificationService verificationService;

    // ==========================================
    // GET PENDING VERIFICATION QUEUE
    // ==========================================

    @GetMapping
    public AdminAffiliationVerificationQueueResponse getPendingQueue(
            @AuthenticationPrincipal(expression = "userId")
            UUID authenticatedAdminId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        return verificationService.getPendingQueue(
                authenticatedAdminId,
                page,
                size
        );
    }

    // ==========================================
    // VIEW PRIVATE ID-CARD DOCUMENT
    // ==========================================

    @GetMapping("/{verificationRecordId}/document")
    public ResponseEntity<byte[]> getPrivateDocument(
            @AuthenticationPrincipal(expression = "userId")
            UUID authenticatedAdminId,

            @PathVariable UUID verificationRecordId
    ) {

        PrivateVerificationDocumentContent content =
                verificationService.getPendingDocument(
                        authenticatedAdminId,
                        verificationRecordId
                );

        byte[] imageBytes = content.bytes();

        String filename =
                "image/png".equals(content.contentType())
                        ? "verification-document.png"
                        : "verification-document.jpg";

        HttpHeaders headers = new HttpHeaders();

        headers.setContentType(
                MediaType.parseMediaType(content.contentType())
        );

        headers.setContentLength(imageBytes.length);

        headers.setContentDisposition(
                ContentDisposition.inline()
                        .filename(filename)
                        .build()
        );

        // Prevent private ID cards being retained by HTTP caches.

        headers.setCacheControl(
                CacheControl.noStore().mustRevalidate()
        );

        headers.set(HttpHeaders.PRAGMA, "no-cache");
        headers.set("X-Content-Type-Options", "nosniff");

        return ResponseEntity.ok()
                .headers(headers)
                .body(imageBytes);
    }

    // ==========================================
    // VIEW PRIVILEGED AUDIT HISTORY
    // ==========================================

    @GetMapping("/{verificationRecordId}/audit-events")
    public AdminAffiliationVerificationAuditHistoryResponse getAuditHistory(
            @AuthenticationPrincipal(expression = "userId")
            UUID authenticatedAdminId,

            @PathVariable UUID verificationRecordId,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        return verificationService.getAuditHistory(
                authenticatedAdminId,
                verificationRecordId,
                page,
                size
        );
    }

    // ==========================================
    // APPROVE OR REJECT AFFILIATION
    // ==========================================

    @PutMapping("/{verificationRecordId}/decision")
    public AdminAffiliationVerificationDecisionResponse decide(
            @AuthenticationPrincipal(expression = "userId")
            UUID authenticatedAdminId,

            @PathVariable UUID verificationRecordId,

            @RequestBody
            AdminAffiliationVerificationDecisionRequest request
    ) {

        return verificationService.decide(
                authenticatedAdminId,
                verificationRecordId,
                request
        );
    }
}