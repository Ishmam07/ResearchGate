
package com.researchconnect.configs;

import lombok.Getter;
import lombok.Setter;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Getter
@Setter
@ConfigurationProperties(prefix = "researchgate.security.rate-limit")
public class RateLimitPolicyProperties {

    private BucketPolicy otpRequestEmail =
            new BucketPolicy(3, Duration.ofMinutes(15));

    private BucketPolicy otpRequestIp =
            new BucketPolicy(30, Duration.ofMinutes(15));

    private BucketPolicy otpVerifyEmail =
            new BucketPolicy(10, Duration.ofMinutes(15));

    private BucketPolicy otpVerifyIp =
            new BucketPolicy(60, Duration.ofMinutes(15));

    private BucketPolicy otpVerifyChallenge =
            new BucketPolicy(10, Duration.ofMinutes(5));

    // Authenticated ID-card upload protection.
    private BucketPolicy affiliationDocumentUploadUserHourly =
            new BucketPolicy(5, Duration.ofHours(1));

    private BucketPolicy affiliationDocumentUploadUserDaily =
            new BucketPolicy(10, Duration.ofHours(24));

    @Getter
    @Setter
    public static class BucketPolicy {

        private int maxRequests;

        private Duration window;

        public BucketPolicy() {
        }

        public BucketPolicy(
                int maxRequests,
                Duration window
        ) {
            this.maxRequests = maxRequests;
            this.window = window;
        }
    }
}
