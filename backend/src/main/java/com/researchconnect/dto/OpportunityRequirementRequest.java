package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityRequirementType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OpportunityRequirementRequest(

        @NotNull
        OpportunityRequirementType requirementType,

        @NotBlank
        @Size(max = 120)
        String name,

        @Min(0)
        @Max(100)
        Integer displayOrder

) {
}