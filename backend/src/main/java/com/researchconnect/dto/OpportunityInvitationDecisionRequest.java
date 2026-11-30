package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityInvitationStatus;
import jakarta.validation.constraints.NotNull;

public record OpportunityInvitationDecisionRequest(

        @NotNull
        OpportunityInvitationStatus status

) {
}
