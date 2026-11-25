
package com.researchconnect.controller;

import com.researchconnect.dto.AffiliationResponse;
import com.researchconnect.dto.AffiliationUpdateRequest;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AffiliationService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profiles/me/affiliations")
public class AffiliationController {

    @Autowired
    private AffiliationService affiliationService;

    // ==========================================
    // GET MY AFFILIATIONS
    // ==========================================

    @GetMapping
    public ResponseEntity<List<AffiliationResponse>> getMyAffiliations(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal
    ) {

        List<AffiliationResponse> response =
                affiliationService.getMyAffiliations(
                        principal.getUserId()
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // UPDATE MY CURRENT AFFILIATION
    // ==========================================

    @PutMapping("/{affiliationId}")
    public ResponseEntity<AffiliationResponse> updateMyAffiliation(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable
            UUID affiliationId,

            @Valid @RequestBody
            AffiliationUpdateRequest request
    ) {

        AffiliationResponse response =
                affiliationService.updateMyAffiliation(
                        principal.getUserId(),
                        affiliationId,
                        request
                );

        return ResponseEntity.ok(response);
    }
}
