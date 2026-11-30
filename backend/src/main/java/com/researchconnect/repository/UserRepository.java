package com.researchconnect.repository;

import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<User> findByUsernameIgnoreCase(String username);

    /**
     * Locks an active account before an opportunity-related mutation.
     * This prevents operations from proceeding after the account becomes
     * inactive.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT account
            FROM User account
            WHERE account.id = :userId
              AND account.accountStatus = :accountStatus
            """)
    Optional<User> findByIdAndAccountStatusForUpdate(
            @Param("userId") UUID userId,
            @Param("accountStatus") AccountStatus accountStatus
    );

    @Query("""
            SELECT account.credentialVersion
            FROM User account
            WHERE account.id = :userId
            """)
    Optional<Long> findCredentialVersionById(
            @Param("userId") UUID userId
    );
}