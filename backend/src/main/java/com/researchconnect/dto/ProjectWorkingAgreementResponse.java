package com.researchconnect.dto;
import com.researchconnect.enums.ProjectWorkingAgreementStatus;
import java.time.Instant;
import java.util.UUID;
public record ProjectWorkingAgreementResponse(UUID id,UUID projectId,int versionNumber,String title,String content,ProjectWorkingAgreementStatus status,UUID createdByUserId,String createdByUsername,Instant publishedAt,long version,Instant createdAt,Instant updatedAt) {}
