package com.researchconnect.dto;
import com.researchconnect.enums.ProjectTaskPriority;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectTaskCreateRequest(@NotBlank @Size(min=3,max=180) String title,@Size(max=4000) String description,UUID responsibilityId,UUID milestoneId,@NotNull UUID assigneeUserId,@NotNull ProjectTaskPriority priority,LocalDate startDate,LocalDate dueDate) {}
