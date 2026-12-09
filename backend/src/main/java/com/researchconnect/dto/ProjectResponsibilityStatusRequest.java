package com.researchconnect.dto;
import com.researchconnect.enums.ProjectResponsibilityStatus;
import jakarta.validation.constraints.*;
public record ProjectResponsibilityStatusRequest(@NotNull ProjectResponsibilityStatus status,@NotNull @PositiveOrZero Long expectedVersion,@Size(max=1000) String comment) {}
