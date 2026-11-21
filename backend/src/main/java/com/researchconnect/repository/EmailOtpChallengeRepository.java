
package com.researchconnect.repository;

import com.researchconnect.entity.EmailOtpChallenge;
import com.researchconnect.enums.OtpChallengeStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailOtpChallengeRepository
        extends JpaRepository<EmailOtpChallenge, UUID> {

    Optional<EmailOtpChallenge>
    findFirstByEmailAndStatusInOrderByCreatedAtDesc(
            String email,
            Collection<OtpChallengeStatus> statuses
    );

    List<EmailOtpChallenge> findAllByEmailOrderByCreatedAtDesc(
            String email
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT challenge
            FROM EmailOtpChallenge challenge
            WHERE challenge.id = :challengeId
            """)
    Optional<EmailOtpChallenge> findByIdForUpdate(
            @Param("challengeId") UUID challengeId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT challenge
            FROM EmailOtpChallenge challenge
            WHERE challenge.email = :email
              AND challenge.status IN :statuses
            ORDER BY challenge.createdAt DESC
            """)
    List<EmailOtpChallenge> findActiveByEmailForUpdate(
            @Param("email") String email,
            @Param("statuses") Collection<OtpChallengeStatus> statuses
    );
}
