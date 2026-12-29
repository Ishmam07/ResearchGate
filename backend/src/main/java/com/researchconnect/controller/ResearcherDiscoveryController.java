package com.researchconnect.controller;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.ResearcherDiscoveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/researchers")
public class ResearcherDiscoveryController {

    @Autowired
    private ResearcherDiscoveryService researcherDiscoveryService;

    @GetMapping("/{researcherUserId}")
    public ResponseEntity<ResearcherDiscoveryResponse> getResearcherDetails(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID researcherUserId
    ) {
        return ResponseEntity.ok(researcherDiscoveryService.getResearcherDetails(
                principal.getUserId(), researcherUserId
        ));
    }

    // ==========================================
    // SEARCH AND DISCOVER RESEARCHERS
    // ==========================================

    @GetMapping
    public ResponseEntity<ResearcherDiscoveryPageResponse>
    searchResearchers(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @RequestParam(required = false)
            String keyword,

            @RequestParam(required = false)
            ResearchFocusCategory category,

            @RequestParam(required = false)
            String focusName,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size

    ) {

        ResearcherDiscoveryPageResponse response =
                researcherDiscoveryService.searchResearchers(
                        principal.getUserId(),
                        keyword,
                        category,
                        focusName,
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }
}