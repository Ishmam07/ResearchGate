package com.researchconnect.dto;

import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.TaskReviewRole;
import java.time.Instant;
import java.util.UUID;

public record ResearchProjectMemberResponse(
        UUID id,
        UUID projectId,
        UUID userId,
        String username,
        String displayName,
        AffiliationType affiliationType,
        String departmentName,
        String programName,
        ResearchProjectMembershipStatus status,
        Instant joinedAt,
        Instant removedAt,
        long version,
        String recruitmentRoleName,
        TaskReviewRole taskReviewRole,
        String avatarUrl
) {}
