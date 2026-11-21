
package com.researchconnect.exceptions;

import java.time.Instant;

public class OtpFlowException extends RuntimeException {

    public enum Reason {
        EMAIL_NOT_ELIGIBLE,
        EMAIL_POLICY_NOT_CONFIGURED,
        RESEND_COOLDOWN,
        RATE_LIMIT_EXCEEDED,
        ALREADY_VERIFIED,
        EMAIL_DELIVERY_FAILED,
        CHALLENGE_NOT_FOUND,
        REQUEST_CONFLICT
    }

    private final Reason reason;
    private final Instant retryAt;

    private OtpFlowException(
            Reason reason,
            String message,
            Instant retryAt,
            Throwable cause
    ) {
        super(message, cause);
        this.reason = reason;
        this.retryAt = retryAt;
    }

    public Reason getReason() {
        return reason;
    }

    public Instant getRetryAt() {
        return retryAt;
    }

    public static OtpFlowException emailNotEligible() {
        return new OtpFlowException(
                Reason.EMAIL_NOT_ELIGIBLE,
                "This email is not eligible for the selected account type.",
                null,
                null
        );
    }

    public static OtpFlowException emailPolicyNotConfigured() {
        return new OtpFlowException(
                Reason.EMAIL_POLICY_NOT_CONFIGURED,
                "Email eligibility policy is not configured.",
                null,
                null
        );
    }

    public static OtpFlowException resendCooldown(Instant retryAt) {
        return new OtpFlowException(
                Reason.RESEND_COOLDOWN,
                "Please wait before requesting another OTP.",
                retryAt,
                null
        );
    }

    public static OtpFlowException rateLimitExceeded(Instant retryAt) {
        return new OtpFlowException(
                Reason.RATE_LIMIT_EXCEEDED,
                "Too many requests. Please try again later.",
                retryAt,
                null
        );
    }

    public static OtpFlowException alreadyVerified() {
        return new OtpFlowException(
                Reason.ALREADY_VERIFIED,
                "This email challenge has already been verified.",
                null,
                null
        );
    }

    public static OtpFlowException emailDeliveryFailed(Throwable cause) {
        return new OtpFlowException(
                Reason.EMAIL_DELIVERY_FAILED,
                "Unable to deliver the verification email.",
                null,
                cause
        );
    }

    public static OtpFlowException challengeNotFound() {
        return new OtpFlowException(
                Reason.CHALLENGE_NOT_FOUND,
                "OTP challenge was not found.",
                null,
                null
        );
    }

    public static OtpFlowException requestConflict(Throwable cause) {
        return new OtpFlowException(
                Reason.REQUEST_CONFLICT,
                "Another OTP request is being processed. Please retry.",
                null,
                cause
        );
    }
}
