
package com.researchconnect.exceptions;

public class LoginFlowException extends RuntimeException {

    public enum Reason {
        AUTHENTICATION_FAILED
    }

    private final Reason reason;

    private LoginFlowException(
            Reason reason,
            String message,
            Throwable cause
    ) {
        super(message, cause);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public static LoginFlowException authenticationFailed(
            Throwable cause
    ) {
        return new LoginFlowException(
                Reason.AUTHENTICATION_FAILED,
                "Invalid username or password.",
                cause
        );
    }
}
