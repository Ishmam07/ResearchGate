package com.researchconnect.dto;
import com.researchconnect.enums.ProjectAgreementAcknowledgementEventType;
import java.time.Instant;
import java.util.UUID;
public record ProjectAgreementAcknowledgementEventResponse(UUID id,ProjectAgreementAcknowledgementEventType eventType,UUID memberUserId,String memberUsername,String comment,Instant createdAt) {}
