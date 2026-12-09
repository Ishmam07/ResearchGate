package com.researchconnect.dto;

import com.researchconnect.enums.ResearchProjectInvitationStatus;
import jakarta.validation.constraints.NotNull;

public record ResearchProjectInvitationDecisionRequest(
        @NotNull ResearchProjectInvitationStatus status
) {}
