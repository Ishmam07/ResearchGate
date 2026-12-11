package com.researchconnect.service;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.dto.OpportunityManagementPageResponse;
import com.researchconnect.dto.OpportunityRoleOpeningsUpdateRequest;
import com.researchconnect.dto.OpportunityRoleRequest;
import com.researchconnect.dto.OpportunityStatusUpdateRequest;
import com.researchconnect.enums.OpportunityStatus;

import java.util.Map;
import java.util.UUID;

public interface ResearchOpportunityService {

    OpportunityDraftResponse createDraft(
            UUID authenticatedUserId,
            OpportunityDraftRequest request
    );

    OpportunityDraftResponse createDraftForProject(
            UUID authenticatedUserId,
            UUID projectId,
            OpportunityDraftRequest request
    );

    OpportunityManagementPageResponse getMyOpportunities(
            UUID authenticatedUserId,
            UUID projectId,
            OpportunityStatus status,
            int page,
            int size
    );

    OpportunityDraftResponse getMyOpportunity(
            UUID authenticatedUserId,
            UUID opportunityId
    );

    OpportunityDraftResponse updateMyOpportunityStatus(
            UUID authenticatedUserId,
            UUID opportunityId,
            OpportunityStatusUpdateRequest request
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

    OpportunityDraftResponse addRoleToPublishedOpportunity(
            UUID authenticatedUserId,
            UUID opportunityId,
            OpportunityRoleRequest request
    );

    OpportunityDraftResponse updatePublishedRoleOpenings(
            UUID authenticatedUserId,
            UUID opportunityId,
            UUID roleId,
            OpportunityRoleOpeningsUpdateRequest request
    );
}