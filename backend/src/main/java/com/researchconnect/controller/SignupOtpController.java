
package com.researchconnect.controller;

import com.researchconnect.dto.OtpRequest;
import com.researchconnect.dto.OtpRequestResponse;
import com.researchconnect.dto.OtpVerificationRequest;
import com.researchconnect.dto.OtpVerificationResponse;
import com.researchconnect.service.OtpChallengeService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/signup/otp")
public class SignupOtpController {

    @Autowired
    private OtpChallengeService otpChallengeService;

    // ==========================================
    // REQUEST OTP
    // ==========================================

    @PostMapping("/request")
    public ResponseEntity<OtpRequestResponse> requestOtp(
            @Valid @RequestBody OtpRequest request,
            HttpServletRequest httpRequest
    ) {

        String clientIpAddress = httpRequest.getRemoteAddr();

        OtpChallengeService.OtpRequestResult result =
                otpChallengeService.requestOtp(
                        request.email(),
                        request.accountType(),
                        clientIpAddress
                );

        OtpRequestResponse response = new OtpRequestResponse(
                result.challengeId(),
                result.expiresAt(),
                result.resendAvailableAt()
        );

        return ResponseEntity
                .status(HttpStatus.ACCEPTED)
                .body(response);
    }

    // ==========================================
    // VERIFY OTP
    // ==========================================

    @PostMapping("/verify")
    public ResponseEntity<OtpVerificationResponse> verifyOtp(
            @Valid @RequestBody OtpVerificationRequest request,
            HttpServletRequest httpRequest
    ) {

        String clientIpAddress = httpRequest.getRemoteAddr();

        OtpChallengeService.OtpVerificationResult result =
                otpChallengeService.verifyOtp(
                        request.challengeId(),
                        request.otp(),
                        clientIpAddress
                );

        OtpVerificationResponse response =
                new OtpVerificationResponse(
                        result.outcome(),
                        result.remainingAttempts(),
                        result.signupToken(),
                        result.signupTokenExpiresAt()
                );

        return ResponseEntity.ok(response);
    }
}
