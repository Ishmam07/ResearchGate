package com.researchconnect.dto;
import com.researchconnect.enums.ProjectContributionCategory;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectContributionCreateRequest(@NotNull ProjectContributionCategory category,@NotBlank @Size(min=3,max=180) String title,@NotBlank @Size(min=10,max=5000) String description,@NotNull LocalDate contributionDate,UUID taskId,UUID responsibilityId,UUID milestoneId,@Size(max=500) String evidenceReference) {}
