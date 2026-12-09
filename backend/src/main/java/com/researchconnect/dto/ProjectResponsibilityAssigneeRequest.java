package com.researchconnect.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;
public record ProjectResponsibilityAssigneeRequest(@NotNull UUID assigneeUserId,@NotNull @PositiveOrZero Long expectedVersion) {}
