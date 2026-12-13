package com.researchconnect.service;

import com.researchconnect.dto.AdminOpportunityModerationAuditHistoryResponse;
import com.researchconnect.dto.AdminOpportunityModerationItem;
import com.researchconnect.dto.AdminOpportunityModerationPageResponse;
import com.researchconnect.dto.AdminOpportunityModerationRequest;
import com.researchconnect.enums.OpportunityModerationStatus;

import java.util.UUID;

public interface AdminOpportunityModerationService {

    AdminOpportunityModerationPageResponse searchOpportunities(
            UUID authenticatedAdminId,
            OpportunityModerationStatus moderationStatus,
            String query,
            int page,
            int size
    );

    AdminOpportunityModerationItem moderateOpportunity(
            UUID authenticatedAdminId,
            UUID opportunityId,
            AdminOpportunityModerationRequest request
    );

    AdminOpportunityModerationAuditHistoryResponse getAuditHistory(
            UUID authenticatedAdminId,
            UUID opportunityId,
            int page,
            int size
    );
}
