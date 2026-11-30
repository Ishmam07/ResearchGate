package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityApplicationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OpportunityApplicationStatusRequest(

        @NotNull
        OpportunityApplicationStatus status,

        @Size(max = 1000)
        String decisionNote

) {
}
