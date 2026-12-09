package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import java.time.Instant;
import java.util.UUID;

public record ResearchProjectInvitationResponse(
        UUID id,
        UUID projectId,
        String projectTitle,
        ResearchProjectInvitationStatus status,
        String invitationMessage,
        Instant sentAt,
        Instant respondedAt,
        UUID inviterUserId,
        String inviterUsername,
        String inviterDisplayName,
        UUID inviteeUserId,
        String inviteeUsername,
        String inviteeDisplayName,
        String inviteeDepartmentName,
        String inviteeProgramName,
        AffiliationType inviteeAffiliationType,
        long version
) {}
