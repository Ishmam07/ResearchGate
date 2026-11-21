
package com.researchconnect.service.impl;

import com.researchconnect.configs.EmailEligibilityProperties;
import com.researchconnect.enums.AccountType;
import com.researchconnect.exceptions.OtpFlowException;
import com.researchconnect.service.AccountEmailEligibilityService;

import jakarta.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Service
public class AccountEmailEligibilityServiceImpl
        implements AccountEmailEligibilityService {

    private static final Pattern BASIC_EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    @Autowired
    private EmailEligibilityProperties emailEligibilityProperties;

    private Pattern studentPattern;
    private Pattern facultyPattern;

    // ==========================================
    // INITIALIZE EMAIL PATTERNS
    // ==========================================

    @PostConstruct
    public void initializePatterns() {

        studentPattern = compileOptional(
                emailEligibilityProperties.getStudentPattern()
        );

        facultyPattern = compileOptional(
                emailEligibilityProperties.getFacultyPattern()
        );
    }

    // ==========================================
    // VALIDATE AND NORMALIZE EMAIL
    // ==========================================

    @Override
    public String validateAndNormalize(
            String email,
            AccountType accountType
    ) {

        if (email == null || email.isBlank() || accountType == null) {
            throw OtpFlowException.emailNotEligible();
        }

        String normalized = email.trim()
                .toLowerCase(Locale.ROOT);

        if (normalized.length() > 320
                || normalized.chars()
                .anyMatch(Character::isISOControl)
                || !BASIC_EMAIL_PATTERN.matcher(normalized).matches()) {

            throw OtpFlowException.emailNotEligible();
        }

        Pattern eligibilityPattern = switch (accountType) {
            case STUDENT -> studentPattern;
            case FACULTY -> facultyPattern;
        };

        if (eligibilityPattern == null) {
            throw OtpFlowException.emailPolicyNotConfigured();
        }

        if (!eligibilityPattern.matcher(normalized).matches()) {
            throw OtpFlowException.emailNotEligible();
        }

        return normalized;
    }

    // ==========================================
    // COMPILE CONFIGURED EMAIL PATTERN
    // ==========================================

    private static Pattern compileOptional(String expression) {

        if (expression == null || expression.isBlank()) {
            return null;
        }

        try {
            return Pattern.compile(
                    expression.trim(),
                    Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
            );

        } catch (PatternSyntaxException exception) {

            throw new IllegalStateException(
                    "Email eligibility regex is invalid.",
                    exception
            );
        }
    }
}
