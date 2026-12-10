package com.researchconnect.controller;

import com.researchconnect.dto.AdminCollaborationRequestAuditHistoryResponse;
import com.researchconnect.enums.CollaborationRequestAuditRequestType;
import com.researchconnect.service.AdminCollaborationRequestAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/collaboration-request-audit-events")
@RequiredArgsConstructor
public class AdminCollaborationRequestAuditController {

    private final AdminCollaborationRequestAuditService auditService;

    /**
     * Searches the immutable audit history for Opportunity Applications,
     * Opportunity Invitations and Research Project Invitations.
     * Access is restricted to active administrators.
     */
    @GetMapping
    public ResponseEntity<AdminCollaborationRequestAuditHistoryResponse> searchAuditHistory(
            @AuthenticationPrincipal(expression = "userId")
            UUID authenticatedAdminId,

            @RequestParam(required = false)
            CollaborationRequestAuditRequestType requestType,

            @RequestParam(required = false)
            UUID requestId,

            @RequestParam(required = false)
            UUID actorUserId,

            @RequestParam(required = false)
            String actorUsername,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant occurredFrom,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            Instant occurredTo,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {
        return ResponseEntity.ok(
                auditService.searchAuditHistory(
                        authenticatedAdminId,
                        requestType,
                        requestId,
                        actorUserId,
                        actorUsername,
                        occurredFrom,
                        occurredTo,
                        page,
                        size
                )
        );
    }
}
