package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectTaskResponse(UUID id, UUID projectId, UUID responsibilityId, UUID milestoneId,
        String title, String description, UUID assigneeUserId, String assigneeUsername,
        ProjectTaskPriority priority, ProjectTaskStatus status, String blockedReason,
        LocalDate startDate, LocalDate dueDate, Instant completedAt, Instant cancelledAt,
        boolean overdue, long version, Instant createdAt, Instant updatedAt,
        String requirements, String deliverables, int progressPercentage,
        String assigneeDisplayName, String assigneeAvatarUrl, String createdByUsername) {}
