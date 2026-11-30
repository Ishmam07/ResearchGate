package com.researchconnect.repository;

import com.researchconnect.entity.Affiliation;
import com.researchconnect.enums.AffiliationVerificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AffiliationRepository
        extends JpaRepository<Affiliation, UUID> {

    List<Affiliation> findAllByUser_IdOrderByCreatedAtDesc(
            UUID userId
    );

    /**
     * Locks every current and historical affiliation owned by a user.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT affiliation
            FROM Affiliation affiliation
            WHERE affiliation.user.id = :userId
            ORDER BY affiliation.id ASC
            """)
    List<Affiliation> findAllByUserIdForUpdate(
            @Param("userId") UUID userId
    );

    // ==========================================
    // LOCK CURRENT OWNED AFFILIATION FOR UPDATE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Affiliation a
            WHERE a.id = :affiliationId
              AND a.user.id = :userId
              AND a.isCurrent = true
            """)
    Optional<Affiliation> findCurrentOwnedByIdForUpdate(
            @Param("affiliationId") UUID affiliationId,
            @Param("userId") UUID userId
    );

    // ==========================================
    // LOCK AFFILIATION FOR ADMIN REVIEW
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a
            FROM Affiliation a
            WHERE a.id = :affiliationId
            """)
    Optional<Affiliation> findByIdForUpdate(
            @Param("affiliationId") UUID affiliationId
    );

    // ==========================================
    // CURRENT ADMIN-VERIFIED AFFILIATION
    // ==========================================

    @Query("""
            SELECT CASE
                WHEN COUNT(a) > 0 THEN true
                ELSE false
            END
            FROM Affiliation a
            WHERE a.user.id = :userId

              AND a.institutionCode = :institutionCode

              AND a.verificationStatus = :verificationStatus

              AND a.isCurrent = true

              AND a.verifiedAt IS NOT NULL

              AND a.verifiedBy IS NOT NULL

              AND EXISTS (
                  SELECT verificationRecord.id
                  FROM VerificationRecord verificationRecord
                  WHERE verificationRecord.affiliation.id = a.id

                    AND verificationRecord.user.id = a.user.id

                    AND verificationRecord.status =
                        com.researchconnect.enums.VerificationStatus.VERIFIED

                    AND verificationRecord.verificationMethod =
                        'ADMIN_ID_CARD_REVIEW'

                    AND verificationRecord.reviewedAt IS NOT NULL

                    AND verificationRecord.reviewer.id =
                        a.verifiedBy.id

                    AND (
                        (
                            a.affiliationType =
                                com.researchconnect.enums.AffiliationType.STUDENT

                            AND verificationRecord.claimType =
                                com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                        )

                        OR

                        (
                            a.affiliationType =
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
    boolean existsCurrentVerifiedAffiliation(
            @Param("userId") UUID userId,

            @Param("institutionCode") String institutionCode,

            @Param("verificationStatus")
            AffiliationVerificationStatus verificationStatus
    );

    // ==========================================
// EXACT SELECTED AFFILIATION: ADMIN-VERIFIED
// ==========================================

    @Query("""
        SELECT CASE
            WHEN COUNT(a) > 0 THEN true
            ELSE false
        END
        FROM Affiliation a
        WHERE a.id = :affiliationId
          AND a.user.id = :userId
          AND a.institutionCode = :institutionCode
          AND a.verificationStatus = :verificationStatus
          AND a.isCurrent = true
          AND a.verifiedAt IS NOT NULL
          AND a.verifiedBy IS NOT NULL

          AND EXISTS (
              SELECT vr.id
              FROM VerificationRecord vr
              WHERE vr.affiliation.id = a.id
                AND vr.user.id = a.user.id
                AND vr.status =
                    com.researchconnect.enums.VerificationStatus.VERIFIED
                AND vr.verificationMethod = 'ADMIN_ID_CARD_REVIEW'
                AND vr.reviewedAt IS NOT NULL
                AND vr.reviewer.id = a.verifiedBy.id

                AND (
                    (
                        a.affiliationType =
                            com.researchconnect.enums.AffiliationType.STUDENT
                        AND vr.claimType =
                            com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                    )
                    OR
                    (
                        a.affiliationType =
                            com.researchconnect.enums.AffiliationType.FACULTY
                        AND vr.claimType =
                            com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION
                    )
                )

                AND EXISTS (
                    SELECT ur.user.id
                    FROM UserRole ur
                    JOIN ur.role roleDefinition
                    WHERE ur.user.id = vr.reviewer.id
                      AND roleDefinition.code = 'ADMIN'
                )
          )
        """)
    boolean existsCurrentVerifiedAffiliationById(
            @Param("affiliationId") UUID affiliationId,
            @Param("userId") UUID userId,
            @Param("institutionCode") String institutionCode,
            @Param("verificationStatus")
            AffiliationVerificationStatus verificationStatus
    );
}