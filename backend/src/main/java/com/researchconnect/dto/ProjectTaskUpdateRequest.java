package com.researchconnect.dto;
import com.researchconnect.enums.ProjectTaskPriority;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record ProjectTaskUpdateRequest(@NotBlank @Size(min=3,max=180) String title,@Size(max=4000) String description,@NotNull ProjectTaskPriority priority,LocalDate startDate,LocalDate dueDate,@NotNull @PositiveOrZero Long expectedVersion) {}
