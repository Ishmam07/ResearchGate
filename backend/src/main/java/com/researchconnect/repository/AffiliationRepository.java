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

    // Check whether the user has a currently verified
    // affiliation with the requested institution.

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
            """)
    boolean existsCurrentVerifiedAffiliation(
            @Param("userId") UUID userId,
            @Param("institutionCode") String institutionCode,
            @Param("verificationStatus")
            AffiliationVerificationStatus verificationStatus
    );
}