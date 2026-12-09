package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.util.UUID;
public record ProjectResponsibilityEventResponse(UUID id,ProjectResponsibilityEventType eventType,UUID actorUserId,String actorUsername,ProjectResponsibilityStatus fromStatus,ProjectResponsibilityStatus toStatus,UUID previousAssigneeUserId,UUID newAssigneeUserId,String detail,Instant createdAt) {}
