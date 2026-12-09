
package com.researchconnect.repository;

import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchFocusCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResearcherProfileRepository
        extends JpaRepository<ResearcherProfile, UUID> {

    @EntityGraph(attributePaths = "focusAreas")
    Optional<ResearcherProfile> findWithFocusAreasByUserId(UUID userId);

    @EntityGraph(attributePaths = "availabilities")
    Optional<ResearcherProfile> findWithAvailabilitiesByUserId(UUID userId);

    // ==========================================
    // RESEARCHER DISCOVERY
    // ==========================================

    // ==========================================
    // EXACT VISIBILITY-AWARE RESEARCHER LOOKUP
    // ==========================================

    @EntityGraph(attributePaths = {"user", "focusAreas"})
    @Query("""
            SELECT profile
            FROM ResearcherProfile profile
            JOIN profile.user account
            WHERE profile.userId = :researcherUserId
              AND account.accountStatus = :activeStatus
              AND (
                    profile.profileVisibility = :publicVisibility
                    OR (
                        profile.profileVisibility = :campusVisibility
                        AND :viewerHasVerifiedDiuAffiliation = true
                        AND EXISTS (
                            SELECT targetAffiliation.id
                            FROM Affiliation targetAffiliation
                            WHERE targetAffiliation.user.id = account.id
                              AND targetAffiliation.institutionCode = :institutionCode
                              AND targetAffiliation.verificationStatus = :verifiedStatus
                              AND targetAffiliation.isCurrent = true
                              AND targetAffiliation.verifiedAt IS NOT NULL
                              AND targetAffiliation.verifiedBy IS NOT NULL
                              AND EXISTS (
                                  SELECT targetVerificationRecord.id
                                  FROM VerificationRecord targetVerificationRecord
                                  WHERE targetVerificationRecord.affiliation.id = targetAffiliation.id
                                    AND targetVerificationRecord.user.id = account.id
                                    AND targetVerificationRecord.status = com.researchconnect.enums.VerificationStatus.VERIFIED
                                    AND targetVerificationRecord.verificationMethod = 'ADMIN_ID_CARD_REVIEW'
                                    AND targetVerificationRecord.reviewedAt IS NOT NULL
                                    AND targetVerificationRecord.reviewer.id = targetAffiliation.verifiedBy.id
                                    AND (
                                        (targetAffiliation.affiliationType = com.researchconnect.enums.AffiliationType.STUDENT
                                         AND targetVerificationRecord.claimType = com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION)
                                        OR
                                        (targetAffiliation.affiliationType = com.researchconnect.enums.AffiliationType.FACULTY
                                         AND targetVerificationRecord.claimType = com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION)
                                    )
                                    AND EXISTS (
                                        SELECT targetReviewerRole.user.id
                                        FROM UserRole targetReviewerRole
                                        JOIN targetReviewerRole.role targetReviewerRoleDefinition
                                        WHERE targetReviewerRole.user.id = targetVerificationRecord.reviewer.id
                                          AND targetReviewerRoleDefinition.code = 'ADMIN'
                                    )
                              )
                        )
                    )
              )
            """)
    Optional<ResearcherProfile> findVisibleResearcherByUserId(
            @Param("researcherUserId") UUID researcherUserId,
            @Param("activeStatus") AccountStatus activeStatus,
            @Param("publicVisibility") ProfileVisibility publicVisibility,
            @Param("campusVisibility") ProfileVisibility campusVisibility,
            @Param("viewerHasVerifiedDiuAffiliation") boolean viewerHasVerifiedDiuAffiliation,
            @Param("institutionCode") String institutionCode,
            @Param("verifiedStatus") AffiliationVerificationStatus verifiedStatus
    );

    @EntityGraph(attributePaths = "user")
    @Query(
            value = """
                    SELECT profile
                    FROM ResearcherProfile profile
                    JOIN profile.user account
                    WHERE account.accountStatus = :activeStatus

                      AND (
                          profile.profileVisibility = :publicVisibility

                          OR (
                              profile.profileVisibility = :campusVisibility
                              AND :viewerHasVerifiedDiuAffiliation = true

                              AND EXISTS (
                                  SELECT targetAffiliation.id
                                  FROM Affiliation targetAffiliation
                                  WHERE targetAffiliation.user.id = account.id

                                    AND targetAffiliation.institutionCode = :institutionCode

                                    AND targetAffiliation.verificationStatus = :verifiedStatus

                                    AND targetAffiliation.isCurrent = true

                                    AND targetAffiliation.verifiedAt IS NOT NULL

                                    AND targetAffiliation.verifiedBy IS NOT NULL

                                    AND EXISTS (
                                        SELECT targetVerificationRecord.id
                                        FROM VerificationRecord targetVerificationRecord
                                        WHERE targetVerificationRecord.affiliation.id =
                                              targetAffiliation.id

                                          AND targetVerificationRecord.user.id =
                                              targetAffiliation.user.id

                                          AND targetVerificationRecord.status =
                                              com.researchconnect.enums.VerificationStatus.VERIFIED

                                          AND targetVerificationRecord.verificationMethod =
                                              'ADMIN_ID_CARD_REVIEW'

                                          AND targetVerificationRecord.reviewedAt IS NOT NULL

                                          AND targetVerificationRecord.reviewer.id =
                                              targetAffiliation.verifiedBy.id

                                          AND (
                                              (
                                                  targetAffiliation.affiliationType =
                                                      com.researchconnect.enums.AffiliationType.STUDENT

                                                  AND targetVerificationRecord.claimType =
                                                      com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                                              )

                                              OR

                                              (
                                                  targetAffiliation.affiliationType =
                                                      com.researchconnect.enums.AffiliationType.FACULTY

                                                  AND targetVerificationRecord.claimType =
                                                      com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                                              )
                                          )

                                          AND EXISTS (
                                              SELECT targetReviewerRole.user.id
                                              FROM UserRole targetReviewerRole
                                              JOIN targetReviewerRole.role targetReviewerRoleDefinition
                                              WHERE targetReviewerRole.user.id =
                                                    targetVerificationRecord.reviewer.id

                                                AND targetReviewerRoleDefinition.code = 'ADMIN'
                                          )
                                    )
                              )
                          )
                      )

                      AND (
                          :keyword = ''

                          OR LOWER(profile.displayName)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(account.username)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(profile.biography, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR EXISTS (
                              SELECT keywordFocus.id
                              FROM ResearcherProfileFocusArea keywordFocus
                              WHERE keywordFocus.researcherProfile = profile
                                AND LOWER(keywordFocus.name)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )
                      )

                      AND (
                          (
                              :focusCategory IS NULL
                              AND :focusName = ''
                          )

                          OR EXISTS (
                              SELECT filterFocus.id
                              FROM ResearcherProfileFocusArea filterFocus
                              WHERE filterFocus.researcherProfile = profile

                                AND (
                                    :focusCategory IS NULL
                                    OR filterFocus.category = :focusCategory
                                )

                                AND (
                                    :focusName = ''
                                    OR LOWER(filterFocus.name)
                                       LIKE CONCAT('%', LOWER(:focusName), '%')
                                )
                          )
                      )

                    ORDER BY profile.updatedAt DESC, profile.userId ASC
                    """,

            countQuery = """
                    SELECT COUNT(profile.userId)
                    FROM ResearcherProfile profile
                    JOIN profile.user account
                    WHERE account.accountStatus = :activeStatus

                      AND (
                          profile.profileVisibility = :publicVisibility

                          OR (
                              profile.profileVisibility = :campusVisibility
                              AND :viewerHasVerifiedDiuAffiliation = true

                              AND EXISTS (
                                  SELECT targetAffiliation.id
                                  FROM Affiliation targetAffiliation
                                  WHERE targetAffiliation.user.id = account.id

                                    AND targetAffiliation.institutionCode = :institutionCode

                                    AND targetAffiliation.verificationStatus = :verifiedStatus

                                    AND targetAffiliation.isCurrent = true

                                    AND targetAffiliation.verifiedAt IS NOT NULL

                                    AND targetAffiliation.verifiedBy IS NOT NULL

                                    AND EXISTS (
                                        SELECT targetVerificationRecord.id
                                        FROM VerificationRecord targetVerificationRecord
                                        WHERE targetVerificationRecord.affiliation.id =
                                              targetAffiliation.id

                                          AND targetVerificationRecord.user.id =
                                              targetAffiliation.user.id

                                          AND targetVerificationRecord.status =
                                              com.researchconnect.enums.VerificationStatus.VERIFIED

                                          AND targetVerificationRecord.verificationMethod =
                                              'ADMIN_ID_CARD_REVIEW'

                                          AND targetVerificationRecord.reviewedAt IS NOT NULL

                                          AND targetVerificationRecord.reviewer.id =
                                              targetAffiliation.verifiedBy.id

                                          AND (
                                              (
                                                  targetAffiliation.affiliationType =
                                                      com.researchconnect.enums.AffiliationType.STUDENT

                                                  AND targetVerificationRecord.claimType =
                                                      com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                                              )

                                              OR

                                              (
                                                  targetAffiliation.affiliationType =
                                                      com.researchconnect.enums.AffiliationType.FACULTY

                                                  AND targetVerificationRecord.claimType =
                                                      com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                                              )
                                          )

                                          AND EXISTS (
                                              SELECT targetReviewerRole.user.id
                                              FROM UserRole targetReviewerRole
                                              JOIN targetReviewerRole.role targetReviewerRoleDefinition
                                              WHERE targetReviewerRole.user.id =
                                                    targetVerificationRecord.reviewer.id

                                                AND targetReviewerRoleDefinition.code = 'ADMIN'
                                          )
                                    )
                              )
                          )
                      )

                      AND (
                          :keyword = ''

                          OR LOWER(profile.displayName)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(account.username)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(profile.biography, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR EXISTS (
                              SELECT keywordFocus.id
                              FROM ResearcherProfileFocusArea keywordFocus
                              WHERE keywordFocus.researcherProfile = profile
                                AND LOWER(keywordFocus.name)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )
                      )

                      AND (
                          (
                              :focusCategory IS NULL
                              AND :focusName = ''
                          )

                          OR EXISTS (
                              SELECT filterFocus.id
                              FROM ResearcherProfileFocusArea filterFocus
                              WHERE filterFocus.researcherProfile = profile

                                AND (
                                    :focusCategory IS NULL
                                    OR filterFocus.category = :focusCategory
                                )

                                AND (
                                    :focusName = ''
                                    OR LOWER(filterFocus.name)
                                       LIKE CONCAT('%', LOWER(:focusName), '%')
                                )
                          )
                      )
                    """
    )
    Page<ResearcherProfile> searchVisibleResearchers(

            @Param("activeStatus")
            AccountStatus activeStatus,

            @Param("publicVisibility")
            ProfileVisibility publicVisibility,

            @Param("campusVisibility")
            ProfileVisibility campusVisibility,

            @Param("viewerHasVerifiedDiuAffiliation")
            boolean viewerHasVerifiedDiuAffiliation,

            @Param("institutionCode")
            String institutionCode,

            @Param("verifiedStatus")
            AffiliationVerificationStatus verifiedStatus,

            @Param("keyword")
            String keyword,

            @Param("focusCategory")
            ResearchFocusCategory focusCategory,

            @Param("focusName")
            String focusName,

            Pageable pageable
    );

    // Bulk-load creator profiles and their user accounts.
// Used to respect each creator's profile visibility in discovery.

    @EntityGraph(attributePaths = "user")
    List<ResearcherProfile> findAllByUserIdIn(
            Collection<UUID> userIds
    );
}
