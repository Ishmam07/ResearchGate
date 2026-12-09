package com.researchconnect.dto;
import com.researchconnect.enums.ProjectResponsibilityStatus;
import jakarta.validation.constraints.*;
public record ProjectResponsibilityDecisionRequest(@NotNull ProjectResponsibilityStatus decision,@Size(max=1000) String comment) {}
