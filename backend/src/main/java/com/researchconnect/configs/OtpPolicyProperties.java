package com.researchconnect.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "researchconnect.security.otp")
public class OtpPolicyProperties {

    private Duration otpLifetime = Duration.ofMinutes(5);

    private Duration resendCooldown = Duration.ofSeconds(60);

    private int maxFailedAttempts = 5;

    private Duration signupTokenLifetime = Duration.ofMinutes(10);

}