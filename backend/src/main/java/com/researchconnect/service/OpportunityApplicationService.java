package com.researchconnect.service;

import com.researchconnect.dto.OpportunityApplicationPageResponse;
import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityApplicationResponse;
import com.researchconnect.dto.OpportunityApplicationStatusRequest;
import com.researchconnect.enums.OpportunityApplicationStatus;

import java.util.UUID;

public interface OpportunityApplicationService {

    OpportunityApplicationResponse applyToOpportunity(
            UUID authenticatedApplicantId,
            UUID opportunityId,
            OpportunityApplicationRequest request
    );

    OpportunityApplicationPageResponse getMyApplications(
            UUID authenticatedApplicantId,
            OpportunityApplicationStatus status,
            int page,
            int size
    );

    OpportunityApplicationPageResponse getReceivedApplications(
            UUID authenticatedCreatorId,
            OpportunityApplicationStatus status,
            int page,
            int size
    );

    OpportunityApplicationResponse getMyApplication(
            UUID authenticatedApplicantId,
            UUID applicationId
    );

    OpportunityApplicationResponse withdrawApplication(
            UUID authenticatedApplicantId,
            UUID applicationId
    );

    OpportunityApplicationPageResponse getOpportunityApplications(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            OpportunityApplicationStatus status,
            int page,
            int size
    );

    OpportunityApplicationResponse getOpportunityApplication(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            UUID applicationId
    );

    OpportunityApplicationResponse updateApplicationStatus(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            UUID applicationId,
            OpportunityApplicationStatusRequest request
    );
}
