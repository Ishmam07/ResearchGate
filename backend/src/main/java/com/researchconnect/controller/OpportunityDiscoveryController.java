package com.researchconnect.controller;

import com.researchconnect.dto.OpportunityDiscoveryPageResponse;
import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.OpportunityDiscoveryService;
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
@RequestMapping("/api/v1/opportunities")
public class OpportunityDiscoveryController {

    @Autowired
    private OpportunityDiscoveryService opportunityDiscoveryService;


    // ==========================================
    // SEARCH CAMPUS OPPORTUNITIES
    // ==========================================

    @GetMapping
    public ResponseEntity<OpportunityDiscoveryPageResponse>
    searchOpportunities(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @RequestParam(required = false)
            String keyword,

            @RequestParam(required = false)
            String researchArea,

            @RequestParam(required = false)
            OpportunityProjectStage projectStage,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        OpportunityDiscoveryPageResponse response =
                opportunityDiscoveryService.searchOpportunities(

                        principal.getUserId(),

                        keyword,

                        researchArea,

                        projectStage,

                        page,

                        size
                );

        return ResponseEntity.ok(response);
    }


    // ==========================================
    // GET CAMPUS OPPORTUNITY DETAILS
    // ==========================================

    @GetMapping("/{opportunityId}")
    public ResponseEntity<OpportunityDiscoveryResponse>
    getOpportunityDetails(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable
            UUID opportunityId
    ) {

        OpportunityDiscoveryResponse response =
                opportunityDiscoveryService.getOpportunityDetails(
                        principal.getUserId(),
                        opportunityId
                );

        return ResponseEntity.ok(response);
    }
}