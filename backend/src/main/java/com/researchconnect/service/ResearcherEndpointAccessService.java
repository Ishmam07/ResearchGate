package com.researchconnect.service;

import java.util.UUID;

/** Shared service-layer role guard for authenticated researcher-only endpoints. */
public interface ResearcherEndpointAccessService {
    void requireActiveResearcher(UUID userId, boolean lockAccount);
}
