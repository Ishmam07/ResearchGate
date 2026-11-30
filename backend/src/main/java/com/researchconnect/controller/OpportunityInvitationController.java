package com.researchconnect.controller;

import com.researchconnect.dto.OpportunityInvitationCreateRequest;
import com.researchconnect.dto.OpportunityInvitationDecisionRequest;
import com.researchconnect.dto.OpportunityInvitationPageResponse;
import com.researchconnect.dto.OpportunityInvitationResponse;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.OpportunityInvitationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class OpportunityInvitationController {

    private final OpportunityInvitationService invitationService;

    public OpportunityInvitationController(OpportunityInvitationService invitationService) {
        this.invitationService = invitationService;
    }

    /** Opportunity owner sends a role-specific invitation to a discoverable researcher. */
    @PostMapping("/opportunities/{opportunityId}/invitations")
    public ResponseEntity<OpportunityInvitationResponse> createInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @Valid @RequestBody OpportunityInvitationCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                invitationService.createInvitation(
                        principal.getUserId(), opportunityId, request
                )
        );
    }

    /** Invitee inbox, optionally filtered by PENDING/ACCEPTED/REJECTED/CANCELLED. */
    @GetMapping("/opportunity-invitations/me")
    public ResponseEntity<OpportunityInvitationPageResponse> getMyInvitations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) OpportunityInvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                invitationService.getMyInvitations(
                        principal.getUserId(), status, page, size
                )
        );
    }

    /** Invitee-only details endpoint; returns the complete opportunity brief. */
    @GetMapping("/opportunity-invitations/me/{invitationId}")
    public ResponseEntity<OpportunityInvitationResponse> getMyInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID invitationId
    ) {
        return ResponseEntity.ok(
                invitationService.getMyInvitation(principal.getUserId(), invitationId)
        );
    }

    /** Opportunity creator sees invitations sent for that opportunity. */
    @GetMapping("/opportunities/{opportunityId}/invitations")
    public ResponseEntity<OpportunityInvitationPageResponse> getOpportunityInvitations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @RequestParam(required = false) OpportunityInvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                invitationService.getOpportunityInvitations(
                        principal.getUserId(), opportunityId, status, page, size
                )
        );
    }

    /** Invitee accepts or rejects a pending invitation. */
    @PostMapping("/opportunity-invitations/{invitationId}/decision")
    public ResponseEntity<OpportunityInvitationResponse> decideInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID invitationId,
            @Valid @RequestBody OpportunityInvitationDecisionRequest request
    ) {
        return ResponseEntity.ok(
                invitationService.decideInvitation(
                        principal.getUserId(), invitationId, request
                )
        );
    }

    /** Opportunity owner can cancel only invitations that are still pending. */
    @PostMapping("/opportunities/{opportunityId}/invitations/{invitationId}/cancel")
    public ResponseEntity<OpportunityInvitationResponse> cancelInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID opportunityId,
            @PathVariable UUID invitationId
    ) {
        return ResponseEntity.ok(
                invitationService.cancelInvitation(
                        principal.getUserId(), opportunityId, invitationId
                )
        );
    }
}
