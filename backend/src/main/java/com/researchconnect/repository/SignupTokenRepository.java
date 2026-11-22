
package com.researchconnect.repository;

import com.researchconnect.entity.SignupToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SignupTokenRepository
        extends JpaRepository<SignupToken, UUID> {

    Optional<SignupToken> findByTokenDigest(byte[] tokenDigest);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT token
        FROM SignupToken token
        WHERE token.tokenDigest = :tokenDigest
        """)
    Optional<SignupToken> findByTokenDigestForUpdate(
            @Param("tokenDigest") byte[] tokenDigest
    );

    Optional<SignupToken> findByChallenge_Id(UUID challengeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT token
        FROM SignupToken token
        WHERE token.id = :tokenId
        """)
    Optional<SignupToken> findByIdForUpdate(
            @Param("tokenId") UUID tokenId
    );
}
