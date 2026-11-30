package com.researchconnect.service;

import com.researchconnect.dto.OpportunityInvitationCreateRequest;
import com.researchconnect.dto.OpportunityInvitationDecisionRequest;
import com.researchconnect.dto.OpportunityInvitationPageResponse;
import com.researchconnect.dto.OpportunityInvitationResponse;
import com.researchconnect.enums.OpportunityInvitationStatus;

import java.util.UUID;

public interface OpportunityInvitationService {

    OpportunityInvitationResponse createInvitation(
            UUID authenticatedInviterId,
            UUID opportunityId,
            OpportunityInvitationCreateRequest request
    );

    OpportunityInvitationPageResponse getMyInvitations(
            UUID authenticatedInviteeId,
            OpportunityInvitationStatus status,
            int page,
            int size
    );

    OpportunityInvitationResponse getMyInvitation(
            UUID authenticatedInviteeId,
            UUID invitationId
    );

    OpportunityInvitationPageResponse getOpportunityInvitations(
            UUID authenticatedInviterId,
            UUID opportunityId,
            OpportunityInvitationStatus status,
            int page,
            int size
    );

    OpportunityInvitationResponse decideInvitation(
            UUID authenticatedInviteeId,
            UUID invitationId,
            OpportunityInvitationDecisionRequest request
    );

    OpportunityInvitationResponse cancelInvitation(
            UUID authenticatedInviterId,
            UUID opportunityId,
            UUID invitationId
    );
}
