
package com.researchconnect.exceptions;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.security.access.AccessDeniedException;


import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // ==========================================
    // OTP FLOW EXCEPTIONS
    // ==========================================

    @ExceptionHandler(OtpFlowException.class)
    public ResponseEntity<ProblemDetail> handleOtpFlowException(
            OtpFlowException exception
    ) {

        HttpStatus status = switch (exception.getReason()) {

            case EMAIL_NOT_ELIGIBLE ->
                    HttpStatus.BAD_REQUEST;

            case EMAIL_POLICY_NOT_CONFIGURED ->
                    HttpStatus.INTERNAL_SERVER_ERROR;

            case RESEND_COOLDOWN, RATE_LIMIT_EXCEEDED ->
                    HttpStatus.TOO_MANY_REQUESTS;

            case ALREADY_VERIFIED, REQUEST_CONFLICT ->
                    HttpStatus.CONFLICT;

            case EMAIL_DELIVERY_FAILED ->
                    HttpStatus.SERVICE_UNAVAILABLE;

            case CHALLENGE_NOT_FOUND ->
                    HttpStatus.NOT_FOUND;
        };

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                exception.getMessage()
        );

        problem.setTitle("OTP Operation Failed");
        problem.setProperty("code", exception.getReason().name());

        if (exception.getRetryAt() != null) {
            problem.setProperty("retryAt", exception.getRetryAt());
        }

        return ResponseEntity
                .status(status)
                .body(problem);
    }

    // ==========================================
    // PASSWORD RESET FLOW EXCEPTIONS
    // ==========================================

    @ExceptionHandler(PasswordResetFlowException.class)
    public ResponseEntity<ProblemDetail> handlePasswordResetFlowException(
            PasswordResetFlowException exception
    ) {

        HttpStatus status = switch (exception.getReason()) {

            case INVALID_OR_UNAVAILABLE_TOKEN ->
                    HttpStatus.BAD_REQUEST;

            case INVALID_PASSWORD ->
                    HttpStatus.BAD_REQUEST;
        };

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                exception.getMessage()
        );

        problem.setTitle("Password Reset Failed");
        problem.setProperty("code", exception.getReason().name());

        return ResponseEntity
                .status(status)
                .body(problem);
    }

    // ==========================================
    // SIGNUP FLOW EXCEPTIONS
    // ==========================================

    @ExceptionHandler(SignupFlowException.class)
    public ResponseEntity<ProblemDetail> handleSignupFlowException(
            SignupFlowException exception
    ) {

        HttpStatus status = switch (exception.getReason()) {

            case INVALID_PROFILE_INPUT,
                 INVALID_OR_UNAVAILABLE_TOKEN ->
                    HttpStatus.BAD_REQUEST;

            case EMAIL_ALREADY_REGISTERED,
                 USERNAME_ALREADY_TAKEN,
                 ACCOUNT_CREATION_CONFLICT ->
                    HttpStatus.CONFLICT;

            case ROLE_NOT_CONFIGURED ->
                    HttpStatus.INTERNAL_SERVER_ERROR;
        };

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                exception.getMessage()
        );

        problem.setTitle("Signup Operation Failed");
        problem.setProperty("code", exception.getReason().name());

        return ResponseEntity
                .status(status)
                .body(problem);
    }

    // ==========================================
    // LOGIN FLOW EXCEPTIONS
    // ==========================================

    @ExceptionHandler(LoginFlowException.class)
    public ResponseEntity<ProblemDetail> handleLoginFlowException(
            LoginFlowException exception
    ) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                exception.getMessage()
        );

        problem.setTitle("Authentication Failed");
        problem.setProperty("code", exception.getReason().name());

        return ResponseEntity
                .status(HttpStatus.UNAUTHORIZED)
                .body(problem);
    }

    // ==========================================
    // PROFILE FLOW EXCEPTIONS
    // ==========================================

    @ExceptionHandler(ProfileFlowException.class)
    public ResponseEntity<ProblemDetail> handleProfileFlowException(
            ProfileFlowException exception
    ) {

        HttpStatus status = switch (exception.getReason()) {

            case INVALID_PROFILE_INPUT ->
                    HttpStatus.BAD_REQUEST;

            case PROFILE_ALREADY_EXISTS ->
                    HttpStatus.CONFLICT;

            case PROFILE_NOT_FOUND, USER_NOT_FOUND ->
                    HttpStatus.NOT_FOUND;
        };

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                status,
                exception.getMessage()
        );

        problem.setTitle("Profile Operation Failed");
        problem.setProperty("code", exception.getReason().name());

        return ResponseEntity
                .status(status)
                .body(problem);
    }

    // ==========================================
    // REQUEST VALIDATION ERRORS
    // ==========================================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationException(
            MethodArgumentNotValidException exception
    ) {

        List<Map<String, String>> errors =
                exception.getBindingResult()
                        .getFieldErrors()
                        .stream()
                        .map(error -> Map.of(
                                "field",
                                error.getField(),
                                "message",
                                error.getDefaultMessage() == null
                                        ? "Invalid value."
                                        : error.getDefaultMessage()
                        ))
                        .toList();

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more request fields are invalid."
        );

        problem.setTitle("Request Validation Failed");
        problem.setProperty("errors", errors);

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    // ==========================================
    // MALFORMED JSON REQUEST
    // ==========================================

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableRequest(
            HttpMessageNotReadableException exception
    ) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Request body is malformed or contains invalid values."
        );

        problem.setTitle("Invalid Request Body");

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    // ==========================================
    // DATABASE CONFLICTS
    // ==========================================

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "The request conflicts with an existing or protected record."
        );

        problem.setTitle("Resource Conflict");
        problem.setProperty("code", "DATA_INTEGRITY_CONFLICT");

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(problem);
    }


    // ==========================================
// ACCESS DENIED EXCEPTIONS
// ==========================================

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDeniedException(
            AccessDeniedException exception
    ) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                exception.getMessage() == null
                        ? "You are not permitted to perform this operation."
                        : exception.getMessage()
        );

        problem.setTitle("Access Denied");
        problem.setProperty("code", "ACCESS_DENIED");

        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .body(problem);
    }
}
