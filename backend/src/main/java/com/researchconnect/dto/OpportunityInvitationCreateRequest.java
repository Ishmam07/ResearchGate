package com.researchconnect.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record OpportunityInvitationCreateRequest(

        @NotNull
        UUID inviteeUserId,

        @NotNull
        UUID opportunityRoleId,

        @Size(max = 1500)
        String invitationMessage

) {
}
