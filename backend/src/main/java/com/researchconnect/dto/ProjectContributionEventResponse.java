package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.util.UUID;
public record ProjectContributionEventResponse(UUID id,ProjectContributionEventType eventType,UUID actorUserId,String actorUsername,ProjectContributionStatus fromStatus,ProjectContributionStatus toStatus,String detail,Instant createdAt) {}
