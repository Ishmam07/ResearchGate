package com.researchconnect.dto;

import com.researchconnect.enums.ProjectTaskReviewDecision;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProjectTaskReviewRequest(
        @NotNull ProjectTaskReviewDecision decision,
        @Size(max = 3000) String comment) {}
