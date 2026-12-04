
package com.researchconnect.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ProjectMilestoneCreateRequest(

        @NotBlank(message = "Milestone title is required.")
        @Size(min = 3, max = 180)
        String title,

        @Size(min = 1, max = 2000)
        String description,

        LocalDate dueDate,

        @Min(0)
        int displayOrder

) {
}
