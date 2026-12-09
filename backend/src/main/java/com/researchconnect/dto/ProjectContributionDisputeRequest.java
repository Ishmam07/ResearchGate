package com.researchconnect.dto;
import jakarta.validation.constraints.*;
public record ProjectContributionDisputeRequest(@NotBlank @Size(min=10,max=1500) String reason,@NotNull @PositiveOrZero Long expectedVersion) {}
