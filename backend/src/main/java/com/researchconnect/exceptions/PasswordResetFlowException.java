package com.researchconnect.exceptions;

public class PasswordResetFlowException extends RuntimeException {

    public enum Reason {
        INVALID_OR_UNAVAILABLE_TOKEN,
        INVALID_PASSWORD
    }

    private final Reason reason;

    private PasswordResetFlowException(
            Reason reason,
            String message
    ) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public static PasswordResetFlowException invalidOrUnavailableToken() {
        return new PasswordResetFlowException(
                Reason.INVALID_OR_UNAVAILABLE_TOKEN,
                "Password reset authorization is invalid or no longer available."
        );
    }

    public static PasswordResetFlowException invalidPassword() {
        return new PasswordResetFlowException(
                Reason.INVALID_PASSWORD,
                "Password must contain at least 12 characters "
                        + "and no more than 72 UTF-8 bytes."
        );
    }
}