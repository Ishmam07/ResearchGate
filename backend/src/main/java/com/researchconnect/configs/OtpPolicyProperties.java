package com.researchconnect.configs;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "researchconnect.security.otp")
public class OtpPolicyProperties {

    // OTP verification lifetime for signup and password reset.
    private Duration otpLifetime = Duration.ofMinutes(5);

    private Duration resendCooldown = Duration.ofSeconds(60);

    private int maxFailedAttempts = 5;

    // Authorization lifetime after successful signup OTP verification.
    private Duration signupTokenLifetime = Duration.ofMinutes(10);

    // Authorization lifetime after successful password-reset OTP verification.
    private Duration passwordResetTokenLifetime = Duration.ofMinutes(10);
}