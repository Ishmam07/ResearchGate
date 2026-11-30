package com.researchconnect.service;

import com.researchconnect.dto.OpportunityDiscoveryPageResponse;
import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.enums.OpportunityProjectStage;

import java.util.UUID;

public interface OpportunityDiscoveryService {

    OpportunityDiscoveryPageResponse searchOpportunities(
            UUID authenticatedViewerId,
            String keyword,
            String researchArea,
            OpportunityProjectStage projectStage,
            int page,
            int size
    );

    OpportunityDiscoveryResponse getOpportunityDetails(
            UUID authenticatedViewerId,
            UUID opportunityId
    );
}