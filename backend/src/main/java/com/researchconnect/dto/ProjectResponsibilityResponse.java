package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectResponsibilityResponse(UUID id,UUID projectId,String title,String description,ProjectResponsibilityCategory category,ProjectResponsibilityStatus status,UUID assigneeUserId,String assigneeUsername,UUID createdByUserId,LocalDate startDate,LocalDate dueDate,Instant acceptedAt,Instant completedAt,Instant cancelledAt,long version,Instant createdAt,Instant updatedAt) {}
