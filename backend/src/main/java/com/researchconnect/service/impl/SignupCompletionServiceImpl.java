
package com.researchconnect.service.impl;

import com.researchconnect.dto.SignupCompletionRequest;
import com.researchconnect.dto.SignupCompletionResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.EmailOtpChallenge;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.SignupToken;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OtpChallengeStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.exceptions.SignupFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.RoleRepository;
import com.researchconnect.repository.SignupTokenRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.repository.VerificationRecordRepository;
import com.researchconnect.service.OtpCryptographyService;
import com.researchconnect.service.SignupCompletionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Locale;

@Service
public class SignupCompletionServiceImpl
        implements SignupCompletionService {

    private static final String INSTITUTION_CODE = "DIU";

    private static final String INSTITUTION_NAME =
            "Daffodil International University";

    private static final String EMAIL_OWNERSHIP_VERIFICATION_METHOD =
            "EMAIL_OWNERSHIP_OTP";

    @Autowired
    private SignupTokenRepository signupTokenRepository;

    @Autowired
    private OtpCryptographyService otpCryptographyService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private VerificationRecordRepository verificationRecordRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // ==========================================
    // COMPLETE SIGNUP
    // ==========================================

    @Override
    @Transactional
    public SignupCompletionResponse completeSignup(
            SignupCompletionRequest request
    ) {

        validatePassword(request.password());

        String username = normalizeUsername(request.username());

        // ==========================================
        // 1. LOCK AND VALIDATE SIGNUP TOKEN
        // ==========================================

        byte[] tokenDigest =
                otpCryptographyService.digestSignupToken(
                        request.signupToken()
                );

        Instant now = Instant.now();

        SignupToken signupToken = signupTokenRepository
                .findByTokenDigestForUpdate(tokenDigest)
                .orElseThrow(
                        SignupFlowException::invalidOrUnavailableToken
                );

        if (signupToken.getConsumedAt() != null
                || signupToken.getRevokedAt() != null
                || signupToken.getExpiresAt() == null
                || !signupToken.getExpiresAt().isAfter(now)
                || !otpCryptographyService.verifySignupToken(
                request.signupToken(),
                signupToken.getTokenDigest()
        )) {

            throw SignupFlowException.invalidOrUnavailableToken();
        }

        EmailOtpChallenge challenge =
                signupToken.getChallenge();

        if (challenge == null
                || challenge.getStatus() != OtpChallengeStatus.VERIFIED
                || challenge.getVerifiedAt() == null
                || challenge.getClosedAt() != null) {

            throw SignupFlowException.invalidOrUnavailableToken();
        }

        // Email and account type come exclusively from
        // the verified OTP challenge, never from the request.

        String email = challenge.getEmail();

        AccountType accountType =
                challenge.getAccountType();

        if (email == null || accountType == null) {
            throw SignupFlowException.invalidOrUnavailableToken();
        }

        // ==========================================
        // 2. CHECK EXISTING EMAIL
        // ==========================================

        if (userRepository.existsByEmail(email)) {
            throw SignupFlowException.emailAlreadyRegistered();
        }

        // ==========================================
        // 3. CHECK USERNAME AVAILABILITY
        // ==========================================

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw SignupFlowException.usernameAlreadyTaken();
        }

        // ==========================================
        // 4. LOAD SERVER-DEFINED ROLE
        // ==========================================

        Role role = roleRepository.findById(accountType.name())
                .orElseThrow(
                        SignupFlowException::roleNotConfigured
                );

        // ==========================================
        // 5. HASH PASSWORD
        // ==========================================

        String passwordHash =
                passwordEncoder.encode(request.password());

        // ==========================================
        // 6. CREATE USER ACCOUNT
        // ==========================================

        User user = new User();

        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(challenge.getVerifiedAt());

        try {

            user = userRepository.saveAndFlush(user);

        } catch (DataIntegrityViolationException exception) {

            // Database unique constraints remain the final
            // protection against concurrent registrations.

            throw SignupFlowException.accountCreationConflict(
                    exception
            );
        }

        // ==========================================
        // 7. ASSIGN STUDENT / FACULTY ROLE
        // ==========================================

        UserRole userRole = new UserRole();

        userRole.setId(
                new UserRoleId(
                        user.getId(),
                        role.getCode()
                )
        );

        userRole.setUser(user);
        userRole.setRole(role);

        userRoleRepository.save(userRole);

        // ==========================================
        // 8. CREATE PENDING AFFILIATION CLAIM
        // ==========================================

        // Institutional email OTP proves mailbox ownership only.
        // It does not independently prove current student/faculty status.

        Affiliation affiliation = new Affiliation();

        affiliation.setUser(user);
        affiliation.setInstitutionCode(INSTITUTION_CODE);
        affiliation.setInstitutionName(INSTITUTION_NAME);

        affiliation.setAffiliationType(
                AffiliationType.valueOf(accountType.name())
        );

        affiliation.setVerificationStatus(
                AffiliationVerificationStatus.PENDING
        );

        affiliation.setCurrent(true);

        // verifiedAt and verifiedBy intentionally remain null.
        affiliation.setSubmittedAt(now);

        affiliationRepository.save(affiliation);

        // ==========================================
        // 9. CREATE PENDING AFFILIATION VERIFICATION RECORD
        // ==========================================

        VerificationRecord verificationRecord =
                new VerificationRecord();

        verificationRecord.setUser(user);
        verificationRecord.setAffiliation(affiliation);

        verificationRecord.setClaimType(
                accountType == AccountType.STUDENT
                        ? VerificationClaimType.STUDENT_AFFILIATION
                        : VerificationClaimType.FACULTY_AFFILIATION
        );

        verificationRecord.setVerificationMethod(
                EMAIL_OWNERSHIP_VERIFICATION_METHOD
        );

        verificationRecord.setStatus(
                VerificationStatus.PENDING
        );

        // This record tracks the pending affiliation claim.
        // Email OTP evidence is not affiliation approval.
        // A separate authorized verification process is required.

        verificationRecordRepository.save(verificationRecord);

        // ==========================================
        // 10. CONSUME SIGNUP TOKEN AND OTP CHALLENGE
        // ==========================================

        signupToken.setConsumedAt(now);

        challenge.setStatus(OtpChallengeStatus.CONSUMED);
        challenge.setClosedAt(now);

        // No ResearcherProfile is created here.
        // The user will create and manage it after login.

        // Everything commits within this single transaction.
        // Any failure rolls back the complete signup.

        return new SignupCompletionResponse(
                "Account created successfully. Institutional email ownership verified; affiliation verification is pending.",
                user.getId(),
                username,
                email,
                accountType,
                INSTITUTION_NAME,
                AffiliationVerificationStatus.PENDING
        );
    }

    // ==========================================
    // PASSWORD VALIDATION
    // ==========================================

    private void validatePassword(String password) {

        if (password == null
                || password.codePointCount(0, password.length()) < 12) {

            throw SignupFlowException.invalidProfileInput();
        }

        byte[] passwordBytes =
                password.getBytes(StandardCharsets.UTF_8);

        try {

            // BCrypt supports a maximum of 72 input bytes.
            if (passwordBytes.length > 72) {
                throw SignupFlowException.invalidProfileInput();
            }

        } finally {
            Arrays.fill(passwordBytes, (byte) 0);
        }
    }

    // ==========================================
    // USERNAME NORMALIZATION
    // ==========================================

    private String normalizeUsername(String username) {

        if (username == null) {
            throw SignupFlowException.invalidProfileInput();
        }

        String normalized =
                username.strip().toLowerCase(Locale.ROOT);

        if (normalized.length() < 3
                || normalized.length() > 30
                || !normalized.matches("^[a-z0-9._-]+$")) {

            throw SignupFlowException.invalidProfileInput();
        }

        return normalized;
    }
}
