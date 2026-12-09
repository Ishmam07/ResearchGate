package com.researchconnect.dto;
import com.researchconnect.enums.ProjectResponsibilityCategory;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
public record ProjectResponsibilityUpdateRequest(@NotBlank @Size(min=3,max=180) String title,@Size(max=3000) String description,@NotNull ProjectResponsibilityCategory category,LocalDate startDate,LocalDate dueDate,@NotNull @PositiveOrZero Long expectedVersion) {}
