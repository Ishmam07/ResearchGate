package com.researchconnect.dto;
import com.researchconnect.enums.ProjectResponsibilityCategory;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectResponsibilityCreateRequest(@NotBlank @Size(min=3,max=180) String title,@Size(max=3000) String description,@NotNull ProjectResponsibilityCategory category,@NotNull UUID assigneeUserId,LocalDate startDate,LocalDate dueDate) {}
