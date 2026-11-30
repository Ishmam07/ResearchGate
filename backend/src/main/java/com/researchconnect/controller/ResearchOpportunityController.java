package com.researchconnect.controller;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.ResearchOpportunityService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/opportunities")
public class ResearchOpportunityController {

    @Autowired
    private ResearchOpportunityService researchOpportunityService;


    // ==========================================
    // CREATE DRAFT
    // ==========================================

    @PostMapping("/drafts")
    public ResponseEntity<OpportunityDraftResponse> createDraft(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            OpportunityDraftRequest request
    ) {

        OpportunityDraftResponse response =
                researchOpportunityService.createDraft(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // ==========================================
    // GET MY DRAFT
    // ==========================================

    @GetMapping("/drafts/{opportunityId}")
    public ResponseEntity<OpportunityDraftResponse> getMyDraft(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID opportunityId
    ) {

        OpportunityDraftResponse response =
                researchOpportunityService.getMyDraft(
                        principal.getUserId(),
                        opportunityId
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // FULL UPDATE
    // ==========================================

    @PutMapping("/drafts/{opportunityId}")
    public ResponseEntity<OpportunityDraftResponse> updateDraft(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID opportunityId,

            @Valid @RequestBody
            OpportunityDraftRequest request
    ) {

        OpportunityDraftResponse response =
                researchOpportunityService.updateDraft(
                        principal.getUserId(),
                        opportunityId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // PARTIAL UPDATE
    // ==========================================

    @PatchMapping("/drafts/{opportunityId}")
    public ResponseEntity<OpportunityDraftResponse> patchDraft(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID opportunityId,

            @RequestBody
            Map<String, Object> changes
    ) {

        OpportunityDraftResponse response =
                researchOpportunityService.patchDraft(
                        principal.getUserId(),
                        opportunityId,
                        changes
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // PUBLISH DRAFT
    // ==========================================

    @PostMapping("/drafts/{opportunityId}/publish")
    public ResponseEntity<OpportunityDraftResponse> publishDraft(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID opportunityId
    ) {

        OpportunityDraftResponse response =
                researchOpportunityService.publishDraft(
                        principal.getUserId(),
                        opportunityId
                );

        return ResponseEntity.ok(response);
    }
}