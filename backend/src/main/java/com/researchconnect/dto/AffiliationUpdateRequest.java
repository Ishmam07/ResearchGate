
package com.researchconnect.dto;

import jakarta.validation.constraints.Size;

public record AffiliationUpdateRequest(

        @Size(
                max = 150,
                message = "Department name cannot exceed 150 characters."
        )
        String departmentName,

        @Size(
                max = 150,
                message = "Program name cannot exceed 150 characters."
        )
        String programName

) {
}
