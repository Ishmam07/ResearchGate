package com.researchconnect.dto;
import com.researchconnect.enums.ProjectAgreementAcknowledgementStatus;
import java.time.Instant;
import java.util.UUID;
public record ProjectWorkingAgreementAcknowledgementResponse(UUID id,UUID agreementId,UUID memberUserId,String memberUsername,ProjectAgreementAcknowledgementStatus status,String comment,Instant actedAt,long version) {}
