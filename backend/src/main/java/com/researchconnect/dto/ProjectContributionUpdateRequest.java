package com.researchconnect.dto;
import com.researchconnect.enums.ProjectContributionCategory;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record ProjectContributionUpdateRequest(@NotNull ProjectContributionCategory category,@NotBlank @Size(min=3,max=180) String title,@NotBlank @Size(min=10,max=5000) String description,@NotNull LocalDate contributionDate,@Size(max=500) String evidenceReference,@NotNull @PositiveOrZero Long expectedVersion) {}
