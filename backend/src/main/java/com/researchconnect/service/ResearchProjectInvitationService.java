package com.researchconnect.service;

import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.dto.ResearchProjectInvitationDecisionRequest;
import com.researchconnect.dto.ResearchProjectInvitationPageResponse;
import com.researchconnect.dto.ResearchProjectInvitationResponse;
import com.researchconnect.dto.ResearchProjectMemberResponse;
import com.researchconnect.dto.ResearchProjectTeamResponse;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import java.util.UUID;

public interface ResearchProjectInvitationService {
    ResearchProjectInvitationResponse createInvitation(UUID ownerId, UUID projectId, ResearchProjectInvitationCreateRequest request);
    ResearchProjectInvitationPageResponse getMyInvitations(UUID inviteeId, ResearchProjectInvitationStatus status, int page, int size);
    ResearchProjectInvitationPageResponse getProjectInvitations(UUID ownerId, UUID projectId, ResearchProjectInvitationStatus status, int page, int size);
    ResearchProjectInvitationPageResponse getSentInvitations(
            UUID ownerId,
            ResearchProjectInvitationStatus status,
            int page,
            int size
    );
    ResearchProjectInvitationResponse decideInvitation(UUID inviteeId, UUID invitationId, ResearchProjectInvitationDecisionRequest request);
    ResearchProjectInvitationResponse cancelInvitation(UUID ownerId, UUID projectId, UUID invitationId);
    ResearchProjectTeamResponse getProjectTeam(UUID userId, UUID projectId);
    ResearchProjectMemberResponse removeMember(UUID ownerId, UUID projectId, UUID memberId);
    void cancelPendingInvitationsForProject(UUID projectId);
}
