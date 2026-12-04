package com.researchconnect.controller;

import com.researchconnect.dto.OpportunityApplicationPageResponse;
import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityApplicationResponse;
import com.researchconnect.dto.OpportunityApplicationStatusRequest;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.OpportunityApplicationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class OpportunityApplicationController {

    @Autowired
    private OpportunityApplicationService opportunityApplicationService;

    // =====================================================
    // SUBMIT AN APPLICATION
    // =====================================================

    @PostMapping("/opportunities/{opportunityId}/applications")
    public ResponseEntity<OpportunityApplicationResponse> applyToOpportunity(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @Valid @RequestBody OpportunityApplicationRequest request
    ) {

        OpportunityApplicationResponse response =
                opportunityApplicationService.applyToOpportunity(
                        principal.getUserId(),
                        opportunityId,
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // =====================================================
    // APPLICANT: LIST OWN APPLICATIONS
    // =====================================================

    @GetMapping("/opportunity-applications/me")
    public ResponseEntity<OpportunityApplicationPageResponse> getMyApplications(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) OpportunityApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.getMyApplications(
                        principal.getUserId(),
                        status,
                        page,
                        size
                )
        );
    }

    // =====================================================
    // OPPORTUNITY CREATOR: LIST RECEIVED APPLICATIONS
    // ACROSS ALL OWNED, CURRENT VERIFIED DIU OPPORTUNITIES
    // =====================================================

    @GetMapping("/opportunity-applications/received/me")
    public ResponseEntity<OpportunityApplicationPageResponse> getReceivedApplications(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) OpportunityApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.getReceivedApplications(
                        principal.getUserId(),
                        status,
                        page,
                        size
                )
        );
    }

    // =====================================================
    // APPLICANT: GET OWN APPLICATION
    // =====================================================

    @GetMapping("/opportunity-applications/me/{applicationId}")
    public ResponseEntity<OpportunityApplicationResponse> getMyApplication(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID applicationId
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.getMyApplication(
                        principal.getUserId(),
                        applicationId
                )
        );
    }

    // =====================================================
    // APPLICANT: WITHDRAW
    // =====================================================

    @PostMapping("/opportunity-applications/{applicationId}/withdraw")
    public ResponseEntity<OpportunityApplicationResponse> withdrawApplication(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID applicationId
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.withdrawApplication(
                        principal.getUserId(),
                        applicationId
                )
        );
    }

    // =====================================================
    // OPPORTUNITY CREATOR: LIST APPLICATIONS
    // =====================================================

    @GetMapping("/opportunities/{opportunityId}/applications")
    public ResponseEntity<OpportunityApplicationPageResponse>
    getOpportunityApplications(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @RequestParam(required = false) OpportunityApplicationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.getOpportunityApplications(
                        principal.getUserId(),
                        opportunityId,
                        status,
                        page,
                        size
                )
        );
    }

    // =====================================================
    // OPPORTUNITY CREATOR: GET ONE APPLICATION
    // =====================================================

    @GetMapping("/opportunities/{opportunityId}/applications/{applicationId}")
    public ResponseEntity<OpportunityApplicationResponse>
    getOpportunityApplication(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @PathVariable UUID applicationId
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.getOpportunityApplication(
                        principal.getUserId(),
                        opportunityId,
                        applicationId
                )
        );
    }

    // =====================================================
    // OPPORTUNITY CREATOR: REVIEW APPLICATION
    // =====================================================

    @PatchMapping(
            "/opportunities/{opportunityId}/applications/{applicationId}/status"
    )
    public ResponseEntity<OpportunityApplicationResponse>
    updateApplicationStatus(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @PathVariable UUID applicationId,
            @Valid @RequestBody OpportunityApplicationStatusRequest request
    ) {

        return ResponseEntity.ok(
                opportunityApplicationService.updateApplicationStatus(
                        principal.getUserId(),
                        opportunityId,
                        applicationId,
                        request
                )
        );
    }
}
