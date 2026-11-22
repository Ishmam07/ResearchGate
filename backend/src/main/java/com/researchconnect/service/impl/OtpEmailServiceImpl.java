package com.researchconnect.service.impl;

import com.researchconnect.enums.AccountType;
import com.researchconnect.exceptions.OtpFlowException;
import com.researchconnect.service.OtpEmailService;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class OtpEmailServiceImpl implements OtpEmailService {

    private static final Pattern OTP_PATTERN =
            Pattern.compile("^[0-9]{6}$");

    @Autowired
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${researchgate.mail.from:}")
    private String fromAddress;

    // ==========================================
    // SEND SIGNUP OTP EMAIL
    // ==========================================

    @Override
    public void sendSignupOtp(
            String email,
            AccountType accountType,
            String otp,
            Duration validity
    ) {

        validateOtpEmailParameters(
                email,
                accountType,
                otp,
                validity
        );

        long expiryMinutes = calculateExpiryMinutes(validity);

        String accountLabel =
                accountType.name().toLowerCase(Locale.ROOT);

        String body =
                "Hello,\n\n"
                        + "Your ResearchGate "
                        + accountLabel
                        + " signup verification code is:\n\n"
                        + otp
                        + "\n\n"
                        + "This code expires in "
                        + expiryMinutes
                        + " minute(s).\n\n"
                        + "Please do not share this code with anyone.\n"
                        + "If you did not request this code, "
                        + "you can safely ignore this email.\n\n"
                        + "ResearchGate Team";

        sendEmail(
                email,
                "ResearchGate - Email Verification",
                body
        );
    }

    // ==========================================
    // SEND PASSWORD RESET OTP EMAIL
    // ==========================================

    @Override
    public void sendPasswordResetOtp(
            String email,
            AccountType accountType,
            String otp,
            Duration validity
    ) {

        validateOtpEmailParameters(
                email,
                accountType,
                otp,
                validity
        );

        long expiryMinutes = calculateExpiryMinutes(validity);

        String accountLabel =
                accountType.name().toLowerCase(Locale.ROOT);

        String body =
                "Hello,\n\n"
                        + "Your ResearchGate "
                        + accountLabel
                        + " account password reset code is:\n\n"
                        + otp
                        + "\n\n"
                        + "This code expires in "
                        + expiryMinutes
                        + " minute(s).\n\n"
                        + "Please do not share this code with anyone.\n"
                        + "If you did not request a password reset, "
                        + "you can safely ignore this email.\n\n"
                        + "ResearchGate Team";

        sendEmail(
                email,
                "ResearchGate - Password Reset Verification",
                body
        );
    }

    // ==========================================
    // VALIDATE OTP EMAIL PARAMETERS
    // ==========================================

    private void validateOtpEmailParameters(
            String email,
            AccountType accountType,
            String otp,
            Duration validity
    ) {

        if (email == null || email.isBlank()
                || accountType == null
                || otp == null
                || !OTP_PATTERN.matcher(otp).matches()
                || validity == null
                || validity.isZero()
                || validity.isNegative()) {

            throw new IllegalArgumentException(
                    "Invalid OTP email parameters."
            );
        }
    }

    // ==========================================
    // CALCULATE OTP EXPIRY
    // ==========================================

    private long calculateExpiryMinutes(Duration validity) {

        return Math.max(
                1,
                (validity.toSeconds() + 59) / 60
        );
    }

    // ==========================================
    // SEND EMAIL
    // ==========================================

    private void sendEmail(
            String email,
            String subject,
            String body
    ) {

        JavaMailSender mailSender =
                mailSenderProvider.getIfAvailable();

        if (mailSender == null
                || fromAddress == null
                || fromAddress.isBlank()) {

            throw OtpFlowException.emailDeliveryFailed(
                    new IllegalStateException(
                            "SMTP mail sender is not configured."
                    )
            );
        }

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromAddress.trim());
        message.setTo(email.trim());
        message.setSubject(subject);
        message.setText(body);

        try {

            mailSender.send(message);

        } catch (MailException exception) {

            throw OtpFlowException.emailDeliveryFailed(
                    exception
            );
        }
    }
}