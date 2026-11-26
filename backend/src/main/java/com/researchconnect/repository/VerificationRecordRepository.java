package com.researchconnect.repository;

import com.researchconnect.dto.AdminAffiliationVerificationQueueItem;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.VerificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VerificationRecordRepository
        extends JpaRepository<VerificationRecord, UUID> {

    // ==========================================
    // USER VERIFICATION HISTORY
    // ==========================================

    List<VerificationRecord> findAllByUser_IdOrderByCreatedAtDesc(
            UUID userId
    );

    Optional<VerificationRecord>
    findFirstByAffiliation_IdAndUser_IdOrderByCreatedAtDescIdDesc(
            UUID affiliationId,
            UUID userId
    );

    boolean existsByAffiliation_IdAndStatus(
            UUID affiliationId,
            VerificationStatus status
    );

    List<VerificationRecord>
    findAllByUser_IdAndStatusOrderByCreatedAtDesc(
            UUID userId,
            VerificationStatus status
    );

    // ==========================================
    // AFFILIATION VERIFICATION HISTORY
    // ==========================================

    List<VerificationRecord>
    findAllByAffiliation_IdAndStatusOrderByCreatedAtDesc(
            UUID affiliationId,
            VerificationStatus status
    );

    // ==========================================
    // FIND AFFILIATION ID WITHOUT LOADING THE ENTITY
    // ==========================================

    @Query("""
            SELECT vr.affiliation.id
            FROM VerificationRecord vr
            WHERE vr.id = :verificationRecordId
            """)
    Optional<UUID> findAffiliationIdById(
            @Param("verificationRecordId") UUID verificationRecordId
    );

    // ==========================================
    // LOCK VERIFICATION REQUEST FOR USER UPLOAD
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<VerificationRecord>
    findFirstByAffiliation_IdAndUser_IdAndStatusAndVerificationMethodInOrderByCreatedAtDescIdDesc(
            UUID affiliationId,
            UUID userId,
            VerificationStatus status,
            Collection<String> verificationMethods
    );

    // ==========================================
    // LOCK VERIFICATION RECORD FOR ADMIN REVIEW
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT vr
            FROM VerificationRecord vr
            WHERE vr.id = :verificationRecordId
            """)
    Optional<VerificationRecord> findByIdForUpdate(
            @Param("verificationRecordId") UUID verificationRecordId
    );

    // ==========================================
    // ADMIN: PENDING ID-CARD REVIEW QUEUE
    // ==========================================

    @Query(
            value = """
                    SELECT new com.researchconnect.dto.AdminAffiliationVerificationQueueItem(
                        vr.id,
                        a.id,
                        u.id,
                        u.username,
                        u.email,
                        a.institutionCode,
                        a.institutionName,
                        a.departmentName,
                        a.programName,
                        a.affiliationType,
                        vr.claimType,
                        vr.status,
                        vr.createdAt,
                        d.contentType,
                        d.fileSizeBytes,
                        d.uploadedAt
                    )
                    FROM VerificationRecord vr
                    JOIN vr.affiliation a
                    JOIN vr.user u
                    JOIN AffiliationVerificationDocument d
                        ON d.verificationRecord.id = vr.id
                    WHERE vr.verificationMethod = 'ID_CARD_SUBMITTED'
                      AND vr.status =
                          com.researchconnect.enums.VerificationStatus.PENDING
                      AND vr.reviewer IS NULL
                      AND vr.reviewedAt IS NULL
                      AND a.user.id = u.id
                      AND a.institutionCode = 'DIU'
                      AND a.isCurrent = true
                      AND a.verificationStatus =
                          com.researchconnect.enums.AffiliationVerificationStatus.PENDING
                      AND d.uploadedBy.id = u.id
                      AND d.deletedAt IS NULL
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
                    ORDER BY vr.createdAt ASC, vr.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(vr.id)
                    FROM VerificationRecord vr
                    JOIN vr.affiliation a
                    JOIN vr.user u
                    JOIN AffiliationVerificationDocument d
                        ON d.verificationRecord.id = vr.id
                    WHERE vr.verificationMethod = 'ID_CARD_SUBMITTED'
                      AND vr.status =
                          com.researchconnect.enums.VerificationStatus.PENDING
                      AND vr.reviewer IS NULL
                      AND vr.reviewedAt IS NULL
                      AND a.user.id = u.id
                      AND a.institutionCode = 'DIU'
                      AND a.isCurrent = true
                      AND a.verificationStatus =
                          com.researchconnect.enums.AffiliationVerificationStatus.PENDING
                      AND d.uploadedBy.id = u.id
                      AND d.deletedAt IS NULL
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
                    """
    )
    Page<AdminAffiliationVerificationQueueItem>
    findPendingIdCardSubmissions(Pageable pageable);
}