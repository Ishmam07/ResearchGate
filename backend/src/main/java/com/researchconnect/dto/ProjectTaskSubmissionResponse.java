package com.researchconnect.dto;

import com.researchconnect.enums.ProjectTaskSubmissionStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectTaskSubmissionResponse(
        UUID id, UUID taskId, UUID submittedByUserId, String submittedByUsername,
        String submittedByDisplayName, String submittedByAvatarUrl, int progressPercentage,
        String updateSummary, String evidenceReference, ProjectTaskSubmissionStatus reviewStatus,
        UUID reviewedByUserId, String reviewedByUsername, String reviewedByDisplayName,
        String reviewedByAvatarUrl, String reviewComment, Instant submittedAt, Instant reviewedAt) {}
