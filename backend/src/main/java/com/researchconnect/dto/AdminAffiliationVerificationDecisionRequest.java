package com.researchconnect.dto;

import com.researchconnect.enums.AdminAffiliationVerificationDecision;

public record AdminAffiliationVerificationDecisionRequest(

        AdminAffiliationVerificationDecision decision,

        String reason

) {
}