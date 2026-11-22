package com.researchconnect.repository;

import com.researchconnect.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findByTokenDigest(byte[] tokenDigest);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM PasswordResetToken token
            WHERE token.tokenDigest = :tokenDigest
            """)
    Optional<PasswordResetToken> findByTokenDigestForUpdate(
            @Param("tokenDigest") byte[] tokenDigest
    );

    Optional<PasswordResetToken> findByChallenge_Id(UUID challengeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT token
            FROM PasswordResetToken token
            WHERE token.id = :id
            """)
    Optional<PasswordResetToken> findByIdForUpdate(
            @Param("id") UUID id
    );
}