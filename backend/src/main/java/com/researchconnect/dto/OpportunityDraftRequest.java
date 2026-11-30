package com.researchconnect.dto;

import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityVisibility;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OpportunityDraftRequest(

        @NotNull
        UUID affiliationId,

        @NotBlank
        @Size(min = 5, max = 180)
        String title,

        @Size(max = 600)
        String summary,

        String abstractText,

        String problemStatement,

        @Size(min = 2, max = 150)
        String researchArea,

        OpportunityProjectStage projectStage,

        String expectedTasks,

        String expectedDeliverables,

        @Digits(integer = 3, fraction = 2)
        @DecimalMin("0.5")
        @DecimalMax("168.0")
        BigDecimal expectedCommitmentHoursPerWeek,

        @Min(1)
        @Max(520)
        Integer durationWeeks,

        LocalDate expectedStartDate,

        Instant applicationDeadlineAt,

        String creditExpectations,

        String dataAccessRestrictions,

        @NotNull
        OpportunityConfidentialityLevel confidentialityLevel,

        @NotNull
        OpportunityVisibility visibility,

        @Valid
        @Size(max = 30)
        List<OpportunityRoleRequest> roles,

        @Valid
        @Size(max = 100)
        List<OpportunityRequirementRequest> requirements

) {
}