package com.researchconnect.controller;

import com.researchconnect.dto.AdminOpportunityModerationAuditHistoryResponse;
import com.researchconnect.dto.AdminOpportunityModerationItem;
import com.researchconnect.dto.AdminOpportunityModerationPageResponse;
import com.researchconnect.dto.AdminOpportunityModerationRequest;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminOpportunityModerationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/opportunities")
@RequiredArgsConstructor
public class AdminOpportunityModerationController {

    private final AdminOpportunityModerationService moderationService;

    @GetMapping
    public ResponseEntity<AdminOpportunityModerationPageResponse> searchOpportunities(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) OpportunityModerationStatus moderationStatus,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(moderationService.searchOpportunities(
                principal.getUserId(), moderationStatus, query, page, size
        ));
    }

    @PatchMapping("/{opportunityId}/moderation")
    public ResponseEntity<AdminOpportunityModerationItem> moderateOpportunity(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @Valid @RequestBody AdminOpportunityModerationRequest request
    ) {
        return ResponseEntity.ok(moderationService.moderateOpportunity(
                principal.getUserId(), opportunityId, request
        ));
    }

    @GetMapping("/{opportunityId}/moderation-audit-events")
    public ResponseEntity<AdminOpportunityModerationAuditHistoryResponse> getAuditHistory(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(moderationService.getAuditHistory(
                principal.getUserId(), opportunityId, page, size
        ));
    }
}
