
package com.researchconnect.controller;

import com.researchconnect.dto.OtpRequest;
import com.researchconnect.dto.PasswordResetCompletionRequest;
import com.researchconnect.dto.PasswordResetCompletionResponse;
import com.researchconnect.dto.PasswordResetOtpRequestResponse;
import com.researchconnect.dto.PasswordResetOtpVerificationRequest;
import com.researchconnect.dto.PasswordResetOtpVerificationResponse;
import com.researchconnect.service.OtpChallengeService;
import com.researchconnect.service.PasswordResetService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/password-reset")
public class PasswordResetController {

    private static final String GENERIC_REQUEST_MESSAGE =
            "If an account exists for this email, "
                    + "password reset instructions will be sent.";

    @Autowired
    private OtpChallengeService otpChallengeService;

    @Autowired
    private PasswordResetService passwordResetService;

    // ==========================================
    // 1. REQUEST PASSWORD RESET OTP
    // ==========================================

    @PostMapping("/otp/request")
    public ResponseEntity<PasswordResetOtpRequestResponse>
    requestPasswordResetOtp(
            @Valid @RequestBody OtpRequest request,
            HttpServletRequest httpRequest
    ) {

        String clientIpAddress = httpRequest.getRemoteAddr();

        otpChallengeService.requestPasswordResetOtp(
                request.email(),
                clientIpAddress
        );

        /*
         * Always return the same generic response.
         *
         * The response does not reveal whether the
         * submitted email belongs to an active account.
         */

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(
                        new PasswordResetOtpRequestResponse(
                                GENERIC_REQUEST_MESSAGE
                        )
                );
    }

    // ==========================================
    // 2. VERIFY PASSWORD RESET OTP
    // ==========================================

    @PostMapping("/otp/verify")
    public ResponseEntity<PasswordResetOtpVerificationResponse>
    verifyPasswordResetOtp(
            @Valid @RequestBody PasswordResetOtpVerificationRequest request,
            HttpServletRequest httpRequest
    ) {

        String clientIpAddress = httpRequest.getRemoteAddr();

        OtpChallengeService.PasswordResetOtpVerificationResult result =
                otpChallengeService.verifyPasswordResetOtp(
                        request.email(),
                        request.otp(),
                        clientIpAddress
                );

        PasswordResetOtpVerificationResponse response =
                new PasswordResetOtpVerificationResponse(
                        result.outcome(),
                        result.remainingAttempts(),
                        result.passwordResetToken(),
                        result.passwordResetTokenExpiresAt()
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // 3. COMPLETE PASSWORD RESET
    // ==========================================

    @PostMapping("/complete")
    public ResponseEntity<PasswordResetCompletionResponse>
    completePasswordReset(
            @Valid @RequestBody PasswordResetCompletionRequest request
    ) {

        PasswordResetCompletionResponse response =
                passwordResetService.completePasswordReset(request);

        return ResponseEntity.ok(response);
    }
}
