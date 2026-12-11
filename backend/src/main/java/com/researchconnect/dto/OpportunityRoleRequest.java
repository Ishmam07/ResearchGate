package com.researchconnect.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record OpportunityRoleRequest(

        UUID id,

        @NotBlank
        @Size(min = 2, max = 100)
        String roleName,

        @Size(max = 3000)
        String description,

        @Size(max = 5000)
        String responsibilities,

        @NotNull
        @Min(1)
        @Max(100)
        Integer openingsTotal,

        @Min(0)
        @Max(100)
        Integer displayOrder,

        @Valid
        @Size(max = 20)
        List<OpportunityRequirementRequest> requirements

) {

    public OpportunityRoleRequest(
            String roleName,
            String description,
            String responsibilities,
            Integer openingsTotal,
            Integer displayOrder,
            List<OpportunityRequirementRequest> requirements
    ) {
        this(null, roleName, description, responsibilities, openingsTotal, displayOrder, requirements);
    }
}