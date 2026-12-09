package com.researchconnect.dto;
import com.researchconnect.enums.*;
import java.time.Instant;
import java.util.UUID;
public record ProjectTaskEventResponse(UUID id,ProjectTaskEventType eventType,UUID actorUserId,String actorUsername,ProjectTaskStatus fromStatus,ProjectTaskStatus toStatus,UUID previousAssigneeUserId,UUID newAssigneeUserId,String detail,Instant createdAt) {}
