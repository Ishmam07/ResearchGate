
package com.researchconnect.dto;

import com.researchconnect.enums.ProjectMilestoneStatus;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ProjectMilestoneUpdateRequest(

        @NotBlank(message = "Milestone title is required.")
        @Size(min = 3, max = 180)
        String title,

        @Size(min = 1, max = 2000)
        String description,

        LocalDate dueDate,

        @NotNull(message = "Milestone status is required.")
        ProjectMilestoneStatus status,

        @Min(0)
        int displayOrder,

        @NotNull(message = "Expected milestone version is required.")
        @PositiveOrZero
        Long expectedVersion

) {
}
