package com.researchconnect.service;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;

import java.util.Map;
import java.util.UUID;

public interface ResearchOpportunityService {

    OpportunityDraftResponse createDraft(
            UUID authenticatedUserId,
            OpportunityDraftRequest request
    );

    OpportunityDraftResponse getMyDraft(
            UUID authenticatedUserId,
            UUID opportunityId
    );

    OpportunityDraftResponse updateDraft(
            UUID authenticatedUserId,
            UUID opportunityId,
            OpportunityDraftRequest request
    );

    OpportunityDraftResponse patchDraft(
            UUID authenticatedUserId,
            UUID opportunityId,
            Map<String, Object> changes
    );

    OpportunityDraftResponse publishDraft(
            UUID authenticatedUserId,
            UUID opportunityId
    );
}