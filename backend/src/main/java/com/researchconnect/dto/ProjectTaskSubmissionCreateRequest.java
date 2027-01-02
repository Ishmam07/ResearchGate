package com.researchconnect.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProjectTaskSubmissionCreateRequest(
        @Min(0) @Max(100) int progressPercentage,
        @NotBlank @Size(min = 10, max = 5000) String updateSummary,
        @Size(max = 1000) String evidenceReference) {}
