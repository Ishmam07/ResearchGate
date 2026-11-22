
package com.researchconnect.exceptions;

public class SignupFlowException extends RuntimeException {

    public enum Reason {

        INVALID_PROFILE_INPUT,
        INVALID_OR_UNAVAILABLE_TOKEN,
        EMAIL_ALREADY_REGISTERED,
        USERNAME_ALREADY_TAKEN,
        ROLE_NOT_CONFIGURED,
        ACCOUNT_CREATION_CONFLICT
    }

    private final Reason reason;

    private SignupFlowException(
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

    public static SignupFlowException invalidProfileInput() {
        return new SignupFlowException(
                Reason.INVALID_PROFILE_INPUT,
                "One or more signup fields contain invalid values.",
                null
        );
    }

    public static SignupFlowException invalidOrUnavailableToken() {
        return new SignupFlowException(
                Reason.INVALID_OR_UNAVAILABLE_TOKEN,
                "Signup token is invalid, expired, revoked, or already used.",
                null
        );
    }

    public static SignupFlowException emailAlreadyRegistered() {
        return new SignupFlowException(
                Reason.EMAIL_ALREADY_REGISTERED,
                "An account already exists for this email.",
                null
        );
    }

    public static SignupFlowException usernameAlreadyTaken() {
        return new SignupFlowException(
                Reason.USERNAME_ALREADY_TAKEN,
                "This username is already taken.",
                null
        );
    }

    public static SignupFlowException roleNotConfigured() {
        return new SignupFlowException(
                Reason.ROLE_NOT_CONFIGURED,
                "The required account role is not configured.",
                null
        );
    }

    public static SignupFlowException accountCreationConflict(
            Throwable cause
    ) {
        return new SignupFlowException(
                Reason.ACCOUNT_CREATION_CONFLICT,
                "The account could not be created because of a conflicting request.",
                cause
        );
    }
}
