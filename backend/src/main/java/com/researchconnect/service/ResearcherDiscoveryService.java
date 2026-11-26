package com.researchconnect.service;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.enums.ResearchFocusCategory;

import java.util.UUID;

public interface ResearcherDiscoveryService {

    ResearcherDiscoveryPageResponse searchResearchers(
            UUID authenticatedViewerId,
            String keyword,
            ResearchFocusCategory focusCategory,
            String focusName,
            int page,
            int size
    );


}