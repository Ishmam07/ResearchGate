package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectContributionResponse(UUID id,UUID projectId,UUID contributorUserId,String contributorUsername,ProjectContributionCategory category,ProjectContributionStatus status,String title,String description,LocalDate contributionDate,UUID taskId,UUID responsibilityId,UUID milestoneId,String evidenceReference,UUID reviewedByUserId,Instant reviewedAt,String reviewComment,String disputeReason,Instant disputedAt,long version,Instant createdAt,Instant updatedAt) {}
