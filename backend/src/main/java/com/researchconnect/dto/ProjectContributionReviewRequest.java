package com.researchconnect.dto;
import com.researchconnect.enums.ProjectContributionStatus;
import jakarta.validation.constraints.*;
public record ProjectContributionReviewRequest(@NotNull ProjectContributionStatus status,@Size(max=1000) String reviewComment,@NotNull @PositiveOrZero Long expectedVersion) {}
