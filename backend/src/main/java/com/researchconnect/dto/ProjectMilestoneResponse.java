
package com.researchconnect.dto;

import com.researchconnect.enums.ProjectMilestoneStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ProjectMilestoneResponse(

        UUID id,

        UUID projectId,

        String title,

        String description,

        LocalDate dueDate,

        ProjectMilestoneStatus status,

        Instant completedAt,

        int displayOrder,

        long version,

        Instant createdAt,

        Instant updatedAt

) {
}
