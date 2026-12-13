package com.researchconnect.repository;

import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface OpportunityDiscoveryRepository
        extends Repository<ResearchOpportunity, UUID> {

    @Query(
            value = """
                    SELECT opportunity
                    FROM ResearchOpportunity opportunity

                    JOIN opportunity.creator creator

                    JOIN opportunity.creatorAffiliation creatorAffiliation

                    LEFT JOIN opportunity.researchProject linkedProject

                    WHERE opportunity.status = :openStatus

                      AND opportunity.moderationStatus = com.researchconnect.enums.OpportunityModerationStatus.VISIBLE

                      AND opportunity.visibility = :campusVisibility

                      AND opportunity.confidentialityLevel =
                          :standardConfidentiality

                      AND (
                          linkedProject IS NULL
                          OR linkedProject.status IN (
                              com.researchconnect.enums.ResearchProjectStatus.DRAFT,
                              com.researchconnect.enums.ResearchProjectStatus.ACTIVE
                          )
                      )

                      AND creator.accountStatus = :activeStatus

                      AND creatorAffiliation.institutionCode =
                          :institutionCode

                      AND creatorAffiliation.verificationStatus =
                          :verifiedStatus

                      AND creatorAffiliation.isCurrent = true

                      AND creatorAffiliation.verifiedAt IS NOT NULL

                      AND creatorAffiliation.verifiedBy IS NOT NULL

                      AND EXISTS (
                          SELECT verificationRecord.id
                          FROM VerificationRecord verificationRecord

                          WHERE verificationRecord.affiliation =
                                creatorAffiliation

                            AND verificationRecord.user = creator

                            AND verificationRecord.status =
                                com.researchconnect.enums.VerificationStatus.VERIFIED

                            AND verificationRecord.verificationMethod =
                                'ADMIN_ID_CARD_REVIEW'

                            AND verificationRecord.reviewedAt IS NOT NULL

                            AND verificationRecord.reviewer =
                                creatorAffiliation.verifiedBy

                            AND (
                                (
                                    creatorAffiliation.affiliationType =
                                        com.researchconnect.enums.AffiliationType.STUDENT

                                    AND verificationRecord.claimType =
                                        com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                                )

                                OR

                                (
                                    creatorAffiliation.affiliationType =
                                        com.researchconnect.enums.AffiliationType.FACULTY

                                    AND verificationRecord.claimType =
                                        com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                                )
                            )

                            AND EXISTS (
                                SELECT reviewerRole.user.id
                                FROM UserRole reviewerRole

                                JOIN reviewerRole.role reviewerRoleDefinition

                                WHERE reviewerRole.user.id =
                                      verificationRecord.reviewer.id

                                  AND reviewerRoleDefinition.code = 'ADMIN'
                            )
                      )

                      AND (
                          :keyword = ''

                          OR LOWER(opportunity.title)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.summary, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.abstractText, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.researchArea, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR EXISTS (
                              SELECT opportunityRole.id
                              FROM OpportunityRole opportunityRole

                              WHERE opportunityRole.opportunity = opportunity

                                AND LOWER(opportunityRole.roleName)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )

                          OR EXISTS (
                              SELECT focusArea.id
                              FROM OpportunityFocusArea focusArea

                              WHERE focusArea.opportunity = opportunity

                                AND LOWER(focusArea.name)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )
                      )

                      AND (
                          :researchArea = ''

                          OR LOWER(COALESCE(opportunity.researchArea, ''))
                             LIKE CONCAT(
                                 '%',
                                 LOWER(:researchArea),
                                 '%'
                             )
                      )

                      AND (
                          :projectStage IS NULL

                          OR opportunity.projectStage = :projectStage
                      )

                    ORDER BY opportunity.publishedAt DESC,
                             opportunity.id DESC
                    """,

            countQuery = """
                    SELECT COUNT(opportunity.id)
                    FROM ResearchOpportunity opportunity

                    JOIN opportunity.creator creator

                    JOIN opportunity.creatorAffiliation creatorAffiliation

                    LEFT JOIN opportunity.researchProject linkedProject

                    WHERE opportunity.status = :openStatus

                      AND opportunity.moderationStatus = com.researchconnect.enums.OpportunityModerationStatus.VISIBLE

                      AND opportunity.visibility = :campusVisibility

                      AND opportunity.confidentialityLevel =
                          :standardConfidentiality

                      AND (
                          linkedProject IS NULL
                          OR linkedProject.status IN (
                              com.researchconnect.enums.ResearchProjectStatus.DRAFT,
                              com.researchconnect.enums.ResearchProjectStatus.ACTIVE
                          )
                      )

                      AND creator.accountStatus = :activeStatus

                      AND creatorAffiliation.institutionCode =
                          :institutionCode

                      AND creatorAffiliation.verificationStatus =
                          :verifiedStatus

                      AND creatorAffiliation.isCurrent = true

                      AND creatorAffiliation.verifiedAt IS NOT NULL

                      AND creatorAffiliation.verifiedBy IS NOT NULL

                      AND EXISTS (
                          SELECT verificationRecord.id
                          FROM VerificationRecord verificationRecord

                          WHERE verificationRecord.affiliation =
                                creatorAffiliation

                            AND verificationRecord.user = creator

                            AND verificationRecord.status =
                                com.researchconnect.enums.VerificationStatus.VERIFIED

                            AND verificationRecord.verificationMethod =
                                'ADMIN_ID_CARD_REVIEW'

                            AND verificationRecord.reviewedAt IS NOT NULL

                            AND verificationRecord.reviewer =
                                creatorAffiliation.verifiedBy

                            AND (
                                (
                                    creatorAffiliation.affiliationType =
                                        com.researchconnect.enums.AffiliationType.STUDENT

                                    AND verificationRecord.claimType =
                                        com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                                )

                                OR

                                (
                                    creatorAffiliation.affiliationType =
                                        com.researchconnect.enums.AffiliationType.FACULTY

                                    AND verificationRecord.claimType =
                                        com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                                )
                            )

                            AND EXISTS (
                                SELECT reviewerRole.user.id
                                FROM UserRole reviewerRole

                                JOIN reviewerRole.role reviewerRoleDefinition

                                WHERE reviewerRole.user.id =
                                      verificationRecord.reviewer.id

                                  AND reviewerRoleDefinition.code = 'ADMIN'
                            )
                      )

                      AND (
                          :keyword = ''

                          OR LOWER(opportunity.title)
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.summary, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.abstractText, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR LOWER(COALESCE(opportunity.researchArea, ''))
                             LIKE CONCAT('%', LOWER(:keyword), '%')

                          OR EXISTS (
                              SELECT opportunityRole.id
                              FROM OpportunityRole opportunityRole

                              WHERE opportunityRole.opportunity = opportunity

                                AND LOWER(opportunityRole.roleName)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )

                          OR EXISTS (
                              SELECT focusArea.id
                              FROM OpportunityFocusArea focusArea

                              WHERE focusArea.opportunity = opportunity

                                AND LOWER(focusArea.name)
                                    LIKE CONCAT('%', LOWER(:keyword), '%')
                          )
                      )

                      AND (
                          :researchArea = ''

                          OR LOWER(COALESCE(opportunity.researchArea, ''))
                             LIKE CONCAT(
                                 '%',
                                 LOWER(:researchArea),
                                 '%'
                             )
                      )

                      AND (
                          :projectStage IS NULL

                          OR opportunity.projectStage = :projectStage
                      )
                    """
    )
    Page<ResearchOpportunity> searchCampusOpportunities(

            @Param("openStatus")
            OpportunityStatus openStatus,

            @Param("campusVisibility")
            OpportunityVisibility campusVisibility,

            @Param("standardConfidentiality")
            OpportunityConfidentialityLevel standardConfidentiality,

            @Param("activeStatus")
            AccountStatus activeStatus,

            @Param("institutionCode")
            String institutionCode,

            @Param("verifiedStatus")
            AffiliationVerificationStatus verifiedStatus,

            @Param("keyword")
            String keyword,

            @Param("researchArea")
            String researchArea,

            @Param("projectStage")
            OpportunityProjectStage projectStage,

            Pageable pageable
    );


    @Query("""
            SELECT opportunity
            FROM ResearchOpportunity opportunity

            JOIN opportunity.creator creator

            JOIN opportunity.creatorAffiliation creatorAffiliation

            LEFT JOIN opportunity.researchProject linkedProject

            WHERE opportunity.id = :opportunityId

              AND opportunity.moderationStatus = com.researchconnect.enums.OpportunityModerationStatus.VISIBLE

              AND opportunity.status =
                  com.researchconnect.enums.OpportunityStatus.OPEN

              AND opportunity.visibility =
                  com.researchconnect.enums.OpportunityVisibility.CAMPUS

              AND opportunity.confidentialityLevel =
                  com.researchconnect.enums.OpportunityConfidentialityLevel.STANDARD

              AND (
                  linkedProject IS NULL
                  OR linkedProject.status IN (
                      com.researchconnect.enums.ResearchProjectStatus.DRAFT,
                      com.researchconnect.enums.ResearchProjectStatus.ACTIVE
                  )
              )

              AND creator.accountStatus =
                  com.researchconnect.enums.AccountStatus.ACTIVE

              AND creatorAffiliation.institutionCode = 'DIU'

              AND creatorAffiliation.verificationStatus =
                  com.researchconnect.enums.AffiliationVerificationStatus.VERIFIED

              AND creatorAffiliation.isCurrent = true

              AND creatorAffiliation.verifiedAt IS NOT NULL

              AND creatorAffiliation.verifiedBy IS NOT NULL

              AND EXISTS (
                  SELECT verificationRecord.id
                  FROM VerificationRecord verificationRecord

                  WHERE verificationRecord.affiliation =
                        creatorAffiliation

                    AND verificationRecord.user = creator

                    AND verificationRecord.status =
                        com.researchconnect.enums.VerificationStatus.VERIFIED

                    AND verificationRecord.verificationMethod =
                        'ADMIN_ID_CARD_REVIEW'

                    AND verificationRecord.reviewedAt IS NOT NULL

                    AND verificationRecord.reviewer =
                        creatorAffiliation.verifiedBy

                    AND (
                        (
                            creatorAffiliation.affiliationType =
                                com.researchconnect.enums.AffiliationType.STUDENT

                            AND verificationRecord.claimType =
                                com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                        )

                        OR

                        (
                            creatorAffiliation.affiliationType =
                                com.researchconnect.enums.AffiliationType.FACULTY

                            AND verificationRecord.claimType =
                                com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                        )
                    )

                    AND EXISTS (
                        SELECT reviewerRole.user.id
                        FROM UserRole reviewerRole

                        JOIN reviewerRole.role reviewerRoleDefinition

                        WHERE reviewerRole.user.id =
                              verificationRecord.reviewer.id

                          AND reviewerRoleDefinition.code = 'ADMIN'
                    )
              )
            """)
    Optional<ResearchOpportunity> findVisibleCampusOpportunityById(
            @Param("opportunityId") UUID opportunityId
    );
}