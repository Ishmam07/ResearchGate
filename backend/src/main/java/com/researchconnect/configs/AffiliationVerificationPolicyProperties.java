package com.researchconnect.configs;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "researchconnect.affiliation-verification")
public class AffiliationVerificationPolicyProperties {

    /**
     * Maximum number of ID-card submissions allowed in one verification cycle.
     * The first upload counts as attempt one; resubmissions use the same cap.
     */
    @Min(1)
    @Max(20)
    private int maxDocumentAttempts = 5;
}
