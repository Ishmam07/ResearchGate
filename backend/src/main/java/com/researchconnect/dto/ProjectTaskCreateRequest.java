package com.researchconnect.dto;
import com.researchconnect.enums.ProjectTaskPriority;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;
public record ProjectTaskCreateRequest(
        @NotBlank @Size(min=3,max=180) String title,
        @Size(max=4000) String description,
        UUID responsibilityId, UUID milestoneId,
        @NotNull UUID assigneeUserId, @NotNull ProjectTaskPriority priority,
        LocalDate startDate, LocalDate dueDate,
        @Size(max=10000) String requirements, @Size(max=5000) String deliverables) {
    public ProjectTaskCreateRequest(String title, String description, UUID responsibilityId, UUID milestoneId, UUID assigneeUserId, ProjectTaskPriority priority, LocalDate startDate, LocalDate dueDate) {
        this(title, description, responsibilityId, milestoneId, assigneeUserId, priority, startDate, dueDate, null, null);
    }
}
