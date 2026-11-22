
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

    @Autowired
    private EmailEligibilityProperties emailEligibilityProperties;

    private Pattern studentEmailPattern;
    private Pattern facultyEmailPattern;

    private static final int REGEX_FLAGS =
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    @PostConstruct
    public void initializeEmailPatterns() {

        try {
            String studentPattern =
                    emailEligibilityProperties.getStudentPattern();

            String facultyPattern =
                    emailEligibilityProperties.getFacultyPattern();

            if (studentPattern == null
                    || studentPattern.isBlank()
                    || facultyPattern == null
                    || facultyPattern.isBlank()) {

                throw OtpFlowException.emailPolicyNotConfigured();
            }

            studentEmailPattern = Pattern.compile(
                    studentPattern,
                    REGEX_FLAGS
            );

            facultyEmailPattern = Pattern.compile(
                    facultyPattern,
                    REGEX_FLAGS
            );

        } catch (PatternSyntaxException exception) {

            throw new IllegalStateException(
                    "Invalid institutional email eligibility pattern.",
                    exception
            );
        }
    }

    @Override
    public ValidatedAccountEmail validateAndClassify(String email) {

        if (email == null || email.isBlank()) {
            throw OtpFlowException.emailNotEligible();
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        boolean studentMatch =
                studentEmailPattern.matcher(normalizedEmail).matches();

        boolean facultyMatch =
                facultyEmailPattern.matcher(normalizedEmail).matches();

        // An email must match exactly one account type.
        if (studentMatch == facultyMatch) {

            if (studentMatch) {
                throw new IllegalStateException(
                        "Student and faculty email patterns overlap."
                );
            }

            throw OtpFlowException.emailNotEligible();
        }

        AccountType detectedAccountType = studentMatch
                ? AccountType.STUDENT
                : AccountType.FACULTY;

        return new ValidatedAccountEmail(
                normalizedEmail,
                detectedAccountType
        );
    }
}
