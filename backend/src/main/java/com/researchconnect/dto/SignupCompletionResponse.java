
package com.researchconnect.dto;

import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationVerificationStatus;

import java.util.UUID;

public record SignupCompletionResponse(

        String message,

        UUID userId,

        String username,

        String email,

        AccountType accountType,

        String institutionName,

        AffiliationVerificationStatus affiliationStatus

) {
}
