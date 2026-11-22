package com.researchconnect.service;

import com.researchconnect.enums.AccountType;

import java.time.Duration;

public interface OtpEmailService {

    void sendSignupOtp(
            String email,
            AccountType accountType,
            String otp,
            Duration validity
    );

    void sendPasswordResetOtp(
            String email,
            AccountType accountType,
            String otp,
            Duration validity
    );
}