
package com.researchconnect.exceptions;

public class ProfileFlowException extends RuntimeException {

    public enum Reason {

        INVALID_PROFILE_INPUT,
        PROFILE_ALREADY_EXISTS,
        PROFILE_NOT_FOUND,
        USER_NOT_FOUND
    }

    private final Reason reason;

    private ProfileFlowException(
            Reason reason,
            String message
    ) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public static ProfileFlowException invalidProfileInput() {
        return new ProfileFlowException(
                Reason.INVALID_PROFILE_INPUT,
                "One or more profile fields contain invalid values."
        );
    }

    public static ProfileFlowException profileAlreadyExists() {
        return new ProfileFlowException(
                Reason.PROFILE_ALREADY_EXISTS,
                "A researcher profile already exists for this account."
        );
    }

    public static ProfileFlowException profileNotFound() {
        return new ProfileFlowException(
                Reason.PROFILE_NOT_FOUND,
                "Researcher profile not found."
        );
    }

    public static ProfileFlowException userNotFound() {
        return new ProfileFlowException(
                Reason.USER_NOT_FOUND,
                "The authenticated account could not be found."
        );
    }
}
