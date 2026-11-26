package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.ResearcherProfileFocusArea;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.service.ResearcherDiscoveryService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResearcherDiscoveryPostgresIntegrationTest {

    private static final String DIU_CODE = "DIU";

    private static final String ADMIN_ID_CARD_REVIEW =
            "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ResearcherDiscoveryService discoveryService;

    // ==========================================
    // SAFETY: VERIFY TEST DATABASE
    // ==========================================

    @BeforeEach
    void verifyTestDatabase() {

        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Integration tests must never run against the development database."
        );
    }

    // ==========================================
    // CAMPUS VISIBILITY AUTHORIZATION
    // ==========================================

    @Test
    void campusProfilesRequireAdminReviewedCurrentDiuAffiliationsOnBothSides() {

        User adminOne = createAdminReviewer("adminreviewer01");
        User adminTwo = createAdminReviewer("adminreviewer02");

        User ordinaryReviewer = createUser(
                "ordinaryreviewer",
                AccountStatus.ACTIVE
        );

        // --------------------------------------
        // VERIFIED VIEWER
        // --------------------------------------

        User verifiedViewer = createUser(
                "verifiedviewer",
                AccountStatus.ACTIVE
        );

        createAffiliation(
                verifiedViewer,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne
        );

        // --------------------------------------
        // PENDING VIEWER
        // --------------------------------------

        User pendingViewer = createUser(
                "pendingviewer",
                AccountStatus.ACTIVE
        );

        createAffiliation(
                pendingViewer,
                DIU_CODE,
                AffiliationVerificationStatus.PENDING,
                true,
                null,
                false,
                null
        );

        // --------------------------------------
        // NON-ADMIN-REVIEWED VIEWER
        // --------------------------------------

        User unapprovedViewer = createUser(
                "unapprovedviewer",
                AccountStatus.ACTIVE
        );

        createAffiliation(
                unapprovedViewer,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                ordinaryReviewer,
                true,
                ordinaryReviewer
        );

        // --------------------------------------
        // OTP-ONLY VIEWER
        // --------------------------------------

        User otpOnlyViewer = createUser(
                "otponlyviewer",
                AccountStatus.ACTIVE
        );

        createAffiliation(
                otpOnlyViewer,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne,
                VerificationClaimType.STUDENT_AFFILIATION,
                "EMAIL_OWNERSHIP_OTP"
        );

        // --------------------------------------
        // VALID CAMPUS TARGET
        // --------------------------------------

        User verifiedTarget = createUser(
                "verifiedtarget",
                AccountStatus.ACTIVE
        );

        ResearcherProfile verifiedProfile = createProfile(
                verifiedTarget,
                "Verified Campus Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                verifiedTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne
        );

        addFocusArea(verifiedProfile, "Python");

        // --------------------------------------
        // PENDING TARGET
        // --------------------------------------

        User pendingTarget = createUser(
                "pendingtarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                pendingTarget,
                "Pending Campus Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                pendingTarget,
                DIU_CODE,
                AffiliationVerificationStatus.PENDING,
                true,
                null,
                false,
                null
        );

        // --------------------------------------
        // REJECTED TARGET
        // --------------------------------------

        User rejectedTarget = createUser(
                "rejectedtarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                rejectedTarget,
                "Rejected Campus Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                rejectedTarget,
                DIU_CODE,
                AffiliationVerificationStatus.REJECTED,
                true,
                null,
                false,
                null
        );

        // --------------------------------------
        // EXPIRED TARGET
        // --------------------------------------

        User expiredTarget = createUser(
                "expiredtarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                expiredTarget,
                "Expired Campus Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                expiredTarget,
                DIU_CODE,
                AffiliationVerificationStatus.EXPIRED,
                true,
                null,
                false,
                null
        );

        // --------------------------------------
        // NON-CURRENT TARGET
        // --------------------------------------

        User formerTarget = createUser(
                "formertarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                formerTarget,
                "Former Campus Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                formerTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                false,
                adminOne,
                true,
                adminOne
        );

        // --------------------------------------
        // DIFFERENT INSTITUTION
        // --------------------------------------

        User otherInstitutionTarget = createUser(
                "otherinstitution",
                AccountStatus.ACTIVE
        );

        createProfile(
                otherInstitutionTarget,
                "Other Institution Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                otherInstitutionTarget,
                "OTHER",
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne
        );

        // --------------------------------------
        // SUSPENDED TARGET
        // --------------------------------------

        User suspendedTarget = createUser(
                "suspendedtarget",
                AccountStatus.SUSPENDED
        );

        createProfile(
                suspendedTarget,
                "Suspended Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                suspendedTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne
        );

        // --------------------------------------
        // PRIVATE TARGET
        // --------------------------------------

        User privateTarget = createUser(
                "privatetarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                privateTarget,
                "Private Researcher",
                ProfileVisibility.PRIVATE
        );

        createAffiliation(
                privateTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne
        );

        // --------------------------------------
        // MISSING AUDIT RECORD
        // --------------------------------------

        User missingAuditTarget = createUser(
                "missingaudit",
                AccountStatus.ACTIVE
        );

        createProfile(
                missingAuditTarget,
                "Missing Audit Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                missingAuditTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                false,
                null
        );

        // --------------------------------------
        // NON-ADMIN REVIEWER
        // --------------------------------------

        User nonAdminReviewedTarget = createUser(
                "nonadminreviewed",
                AccountStatus.ACTIVE
        );

        createProfile(
                nonAdminReviewedTarget,
                "Non Admin Reviewed Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                nonAdminReviewedTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                ordinaryReviewer,
                true,
                ordinaryReviewer
        );

        // --------------------------------------
        // MISMATCHED REVIEWERS
        // --------------------------------------

        User mismatchedReviewerTarget = createUser(
                "mismatchedreviewer",
                AccountStatus.ACTIVE
        );

        createProfile(
                mismatchedReviewerTarget,
                "Mismatched Reviewer Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                mismatchedReviewerTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminTwo
        );

        // --------------------------------------
        // OTP METHOD MUST NEVER APPROVE TARGET
        // --------------------------------------

        User otpOnlyTarget = createUser(
                "otponlytarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                otpOnlyTarget,
                "OTP Only Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                otpOnlyTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne,
                VerificationClaimType.STUDENT_AFFILIATION,
                "EMAIL_OWNERSHIP_OTP"
        );

        // --------------------------------------
        // ID CARD REQUIRED IS NOT APPROVAL
        // --------------------------------------

        User idCardRequiredTarget = createUser(
                "idcardrequiredtarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                idCardRequiredTarget,
                "ID Card Required Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                idCardRequiredTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne,
                VerificationClaimType.STUDENT_AFFILIATION,
                "ID_CARD_REQUIRED"
        );

        // --------------------------------------
        // WRONG AFFILIATION CLAIM TYPE
        // --------------------------------------

        User wrongClaimTypeTarget = createUser(
                "wrongclaimtypetarget",
                AccountStatus.ACTIVE
        );

        createProfile(
                wrongClaimTypeTarget,
                "Wrong Claim Type Researcher",
                ProfileVisibility.CAMPUS
        );

        createAffiliation(
                wrongClaimTypeTarget,
                DIU_CODE,
                AffiliationVerificationStatus.VERIFIED,
                true,
                adminOne,
                true,
                adminOne,
                VerificationClaimType.FACULTY_AFFILIATION,
                ADMIN_ID_CARD_REVIEW
        );

        entityManager.flush();
        entityManager.clear();

        // ======================================
        // VERIFIED VIEWER SEARCH
        // ======================================

        ResearcherDiscoveryPageResponse verifiedResponse =
                discoveryService.searchResearchers(
                        verifiedViewer.getId(),
                        null,
                        null,
                        null,
                        0,
                        50
                );

        Set<UUID> verifiedResultIds =
                verifiedResponse.content()
                        .stream()
                        .map(ResearcherDiscoveryResponse::userId)
                        .collect(Collectors.toSet());

        assertEquals(1, verifiedResponse.totalElements());
        assertEquals(1, verifiedResultIds.size());

        assertTrue(verifiedResultIds.contains(verifiedTarget.getId()));

        assertFalse(verifiedResultIds.contains(pendingTarget.getId()));
        assertFalse(verifiedResultIds.contains(rejectedTarget.getId()));
        assertFalse(verifiedResultIds.contains(expiredTarget.getId()));
        assertFalse(verifiedResultIds.contains(formerTarget.getId()));

        assertFalse(verifiedResultIds.contains(
                otherInstitutionTarget.getId()
        ));

        assertFalse(verifiedResultIds.contains(suspendedTarget.getId()));
        assertFalse(verifiedResultIds.contains(privateTarget.getId()));
        assertFalse(verifiedResultIds.contains(missingAuditTarget.getId()));

        assertFalse(verifiedResultIds.contains(
                nonAdminReviewedTarget.getId()
        ));

        assertFalse(verifiedResultIds.contains(
                mismatchedReviewerTarget.getId()
        ));

        assertFalse(verifiedResultIds.contains(otpOnlyTarget.getId()));
        assertFalse(verifiedResultIds.contains(idCardRequiredTarget.getId()));
        assertFalse(verifiedResultIds.contains(wrongClaimTypeTarget.getId()));

        assertEquals(
                1,
                verifiedResponse.content().get(0).focusAreas().size()
        );

        assertEquals(
                "Python",
                verifiedResponse.content()
                        .get(0)
                        .focusAreas()
                        .get(0)
                        .name()
        );

        // ======================================
        // PENDING VIEWER
        // ======================================

        ResearcherDiscoveryPageResponse pendingResponse =
                discoveryService.searchResearchers(
                        pendingViewer.getId(),
                        null,
                        null,
                        null,
                        0,
                        50
                );

        assertEquals(0, pendingResponse.totalElements());
        assertTrue(pendingResponse.content().isEmpty());

        // ======================================
        // NON-ADMIN-REVIEWED VIEWER
        // ======================================

        ResearcherDiscoveryPageResponse unapprovedResponse =
                discoveryService.searchResearchers(
                        unapprovedViewer.getId(),
                        null,
                        null,
                        null,
                        0,
                        50
                );

        assertEquals(0, unapprovedResponse.totalElements());
        assertTrue(unapprovedResponse.content().isEmpty());

        // ======================================
        // OTP-ONLY VIEWER
        // ======================================

        ResearcherDiscoveryPageResponse otpOnlyResponse =
                discoveryService.searchResearchers(
                        otpOnlyViewer.getId(),
                        null,
                        null,
                        null,
                        0,
                        50
                );

        assertEquals(0, otpOnlyResponse.totalElements());
        assertTrue(otpOnlyResponse.content().isEmpty());
    }

    // ==========================================
    // PUBLIC SEARCH, FILTERING AND PAGINATION
    // ==========================================

    @Test
    void publicProfilesAreDiscoverableWithoutAffiliation() {

        User viewer = createUser(
                "publicviewer",
                AccountStatus.ACTIVE
        );

        User publicTargetOne = createUser(
                "publictargetone",
                AccountStatus.ACTIVE
        );

        ResearcherProfile publicProfileOne = createProfile(
                publicTargetOne,
                "Public Python Researcher One",
                ProfileVisibility.PUBLIC
        );

        addFocusArea(publicProfileOne, "Python");
        addFocusArea(publicProfileOne, "Python for AI");

        User publicTargetTwo = createUser(
                "publictargettwo",
                AccountStatus.ACTIVE
        );

        ResearcherProfile publicProfileTwo = createProfile(
                publicTargetTwo,
                "Public Python Researcher Two",
                ProfileVisibility.PUBLIC
        );

        addFocusArea(publicProfileTwo, "Python");

        User privateTarget = createUser(
                "privatepython",
                AccountStatus.ACTIVE
        );

        ResearcherProfile privateProfile = createProfile(
                privateTarget,
                "Private Python Researcher",
                ProfileVisibility.PRIVATE
        );

        addFocusArea(privateProfile, "Python");

        entityManager.flush();
        entityManager.clear();

        // --------------------------------------
        // SEARCH + CATEGORY FILTER
        // --------------------------------------

        ResearcherDiscoveryPageResponse fullResponse =
                discoveryService.searchResearchers(
                        viewer.getId(),
                        "python",
                        ResearchFocusCategory.SKILL,
                        "python",
                        0,
                        20
                );

        assertEquals(2, fullResponse.totalElements());
        assertEquals(1, fullResponse.totalPages());
        assertEquals(2, fullResponse.content().size());

        Set<UUID> publicIds = Set.of(
                publicTargetOne.getId(),
                publicTargetTwo.getId()
        );

        Set<UUID> returnedIds =
                fullResponse.content()
                        .stream()
                        .map(ResearcherDiscoveryResponse::userId)
                        .collect(Collectors.toSet());

        assertEquals(publicIds, returnedIds);
        assertFalse(returnedIds.contains(privateTarget.getId()));

        ResearcherDiscoveryResponse firstPublicResearcher =
                fullResponse.content()
                        .stream()
                        .filter(researcher ->
                                publicTargetOne.getId().equals(
                                        researcher.userId()
                                )
                        )
                        .findFirst()
                        .orElseThrow();

        assertEquals(
                2,
                firstPublicResearcher.focusAreas().size()
        );

        // --------------------------------------
        // PAGINATION: FIRST PAGE
        // --------------------------------------

        ResearcherDiscoveryPageResponse firstPage =
                discoveryService.searchResearchers(
                        viewer.getId(),
                        "python",
                        ResearchFocusCategory.SKILL,
                        "python",
                        0,
                        1
                );

        assertEquals(1, firstPage.content().size());
        assertEquals(0, firstPage.page());
        assertEquals(1, firstPage.size());

        assertEquals(2, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());

        assertTrue(firstPage.first());
        assertFalse(firstPage.last());

        // --------------------------------------
        // PAGINATION: SECOND PAGE
        // --------------------------------------

        ResearcherDiscoveryPageResponse secondPage =
                discoveryService.searchResearchers(
                        viewer.getId(),
                        "python",
                        ResearchFocusCategory.SKILL,
                        "python",
                        1,
                        1
                );

        assertEquals(1, secondPage.content().size());
        assertEquals(1, secondPage.page());

        assertFalse(secondPage.first());
        assertTrue(secondPage.last());

        assertNotEquals(
                firstPage.content().get(0).userId(),
                secondPage.content().get(0).userId()
        );

        assertTrue(
                publicIds.contains(firstPage.content().get(0).userId())
        );

        assertTrue(
                publicIds.contains(secondPage.content().get(0).userId())
        );
    }

    // ==========================================
    // TEST DATA HELPERS
    // ==========================================

    private User createUser(
            String username,
            AccountStatus accountStatus
    ) {

        User user = new User();

        user.setUsername(username);

        user.setEmail(
                username + "@integration.researchconnect.test"
        );

        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(accountStatus);
        user.setEmailVerifiedAt(Instant.now());

        entityManager.persist(user);
        entityManager.flush();

        return user;
    }

    // ==========================================
    // CREATE ADMIN REVIEWER
    // ==========================================

    private User createAdminReviewer(String username) {

        User admin = createUser(
                username,
                AccountStatus.ACTIVE
        );

        Role adminRole = entityManager.find(
                Role.class,
                "ADMIN"
        );

        assertNotNull(
                adminRole,
                "ADMIN role must exist from the V1 migration."
        );

        UserRole userRole = new UserRole();

        userRole.setId(
                new UserRoleId(
                        admin.getId(),
                        adminRole.getCode()
                )
        );

        userRole.setUser(admin);
        userRole.setRole(adminRole);

        entityManager.persist(userRole);
        entityManager.flush();

        return admin;
    }

    // ==========================================
    // CREATE RESEARCHER PROFILE
    // ==========================================

    private ResearcherProfile createProfile(
            User user,
            String displayName,
            ProfileVisibility visibility
    ) {

        ResearcherProfile profile = new ResearcherProfile();

        profile.setUser(user);
        profile.setDisplayName(displayName);

        profile.setBiography(
                "Integration test profile: " + displayName
        );

        profile.setProfileVisibility(visibility);

        entityManager.persist(profile);

        return profile;
    }

    // ==========================================
    // CREATE AFFILIATION AND AUDIT RECORD
    // ==========================================

    private void createAffiliation(
            User user,
            String institutionCode,
            AffiliationVerificationStatus status,
            boolean current,
            User affiliationReviewer,
            boolean createAuditRecord,
            User auditReviewer
    ) {

        createAffiliation(
                user,
                institutionCode,
                status,
                current,
                affiliationReviewer,
                createAuditRecord,
                auditReviewer,
                VerificationClaimType.STUDENT_AFFILIATION,
                ADMIN_ID_CARD_REVIEW
        );
    }

    private void createAffiliation(
            User user,
            String institutionCode,
            AffiliationVerificationStatus status,
            boolean current,
            User affiliationReviewer,
            boolean createAuditRecord,
            User auditReviewer,
            VerificationClaimType auditClaimType,
            String verificationMethod
    ) {

        Affiliation affiliation = new Affiliation();

        affiliation.setUser(user);
        affiliation.setInstitutionCode(institutionCode);

        affiliation.setInstitutionName(
                DIU_CODE.equals(institutionCode)
                        ? "Daffodil International University"
                        : "Other Institution"
        );

        affiliation.setDepartmentName(
                "Computer Science and Engineering"
        );

        affiliation.setProgramName("BSc in CSE");

        affiliation.setAffiliationType(AffiliationType.STUDENT);

        affiliation.setVerificationStatus(status);
        affiliation.setCurrent(current);
        affiliation.setSubmittedAt(Instant.now());

        if (status == AffiliationVerificationStatus.VERIFIED) {
            affiliation.setVerifiedAt(Instant.now());
        }

        if (affiliationReviewer != null) {
            affiliation.setVerifiedBy(affiliationReviewer);
        }

        entityManager.persist(affiliation);
        entityManager.flush();

        if (createAuditRecord) {

            VerificationRecord record = new VerificationRecord();

            record.setUser(user);
            record.setAffiliation(affiliation);
            record.setClaimType(auditClaimType);
            record.setVerificationMethod(verificationMethod);
            record.setStatus(VerificationStatus.VERIFIED);
            record.setReviewer(auditReviewer);
            record.setReviewedAt(Instant.now());

            entityManager.persist(record);
        }
    }

    // ==========================================
    // ADD SKILL FOCUS AREA
    // ==========================================

    private void addFocusArea(
            ResearcherProfile profile,
            String name
    ) {

        ResearcherProfileFocusArea focusArea =
                new ResearcherProfileFocusArea();

        focusArea.setResearcherProfile(profile);
        focusArea.setCategory(ResearchFocusCategory.SKILL);
        focusArea.setName(name);

        entityManager.persist(focusArea);
    }
}