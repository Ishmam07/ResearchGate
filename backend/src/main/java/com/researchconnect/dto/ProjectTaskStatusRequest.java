package com.researchconnect.dto;
import com.researchconnect.enums.ProjectTaskStatus;
import jakarta.validation.constraints.*;
public record ProjectTaskStatusRequest(@NotNull ProjectTaskStatus status,@Size(max=1000) String blockedReason,@NotNull @PositiveOrZero Long expectedVersion) {}
