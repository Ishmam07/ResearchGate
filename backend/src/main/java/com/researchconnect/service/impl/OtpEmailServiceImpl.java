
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

        long expiryMinutes = Math.max(
                1,
                (validity.toSeconds() + 59) / 60
        );

        String accountLabel =
                accountType.name().toLowerCase(Locale.ROOT);

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(fromAddress.trim());
        message.setTo(email.trim());

        message.setSubject(
                "ResearchGate - Email Verification"
        );

        message.setText(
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
                        + "ResearchGate Team"
        );

        try {

            mailSender.send(message);

        } catch (MailException exception) {

            throw OtpFlowException.emailDeliveryFailed(
                    exception
            );
        }
    }
}
