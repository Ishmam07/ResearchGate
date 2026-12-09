package com.researchconnect.service;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.enums.ResearchFocusCategory;

import java.util.UUID;

public interface ResearcherDiscoveryService {

    ResearcherDiscoveryResponse getResearcherDetails(UUID authenticatedViewerId, UUID researcherUserId);

    ResearcherDiscoveryPageResponse searchResearchers(
            UUID authenticatedViewerId,
            String keyword,
            ResearchFocusCategory focusCategory,
            String focusName,
            int page,
            int size
    );


}