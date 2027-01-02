package com.researchconnect.dto;

import com.researchconnect.enums.TaskReviewRole;
import jakarta.validation.constraints.NotNull;

public record ProjectTaskReviewRoleRequest(@NotNull TaskReviewRole taskReviewRole) {}
