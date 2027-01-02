package com.researchconnect.dto;
import com.researchconnect.enums.ProjectTaskPriority;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record ProjectTaskUpdateRequest(
        @NotBlank @Size(min=3,max=180) String title,
        @Size(max=4000) String description, @NotNull ProjectTaskPriority priority,
        LocalDate startDate, LocalDate dueDate, @NotNull @PositiveOrZero Long expectedVersion,
        @Size(max=10000) String requirements, @Size(max=5000) String deliverables) {
    public ProjectTaskUpdateRequest(String title, String description, ProjectTaskPriority priority, LocalDate startDate, LocalDate dueDate, Long expectedVersion) {
        this(title, description, priority, startDate, dueDate, expectedVersion, null, null);
    }
}
