package com.researchconnect.dto;

import com.researchconnect.enums.AccountLifecycleActionType;
import com.researchconnect.enums.AccountStatus;

import java.time.Instant;

public record AdminAccountLifecycleAuditItem(
        String actorUsername,
        AccountLifecycleActionType actionType,
        AccountStatus previousStatus,
        AccountStatus newStatus,
        String reason,
        Instant occurredAt
) {
}
