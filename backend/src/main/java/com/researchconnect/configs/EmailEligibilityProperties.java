
package com.researchconnect.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "researchconnect.identity.email")
public class EmailEligibilityProperties {

    private String studentPattern = "";

    private String facultyPattern = "";
}
