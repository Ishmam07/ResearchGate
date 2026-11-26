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
}