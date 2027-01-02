package com.researchconnect.dto;

import java.util.List;
import java.util.UUID;

public record ResearchProjectTeamResponse(
        UUID projectId,
        String projectTitle,
        UUID ownerUserId,
        String ownerUsername,
        String ownerDisplayName,
        String ownerAvatarUrl,
        List<ResearchProjectMemberResponse> members
) {}
