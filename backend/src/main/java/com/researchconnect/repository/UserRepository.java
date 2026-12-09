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
     * Locks an active account before a user-owned mutation. Account lifecycle
     * deletion takes the same users-row lock first, so an in-flight profile,
     * affiliation or document update completes before deletion or is rejected
     * after the account becomes terminal.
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

    Optional<User> findByIdAndAccountStatus(UUID userId, AccountStatus accountStatus);

    /** Locks a password-reset owner before the reset-token row is locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT account
            FROM User account
            WHERE account.email = :email
              AND account.accountStatus = :accountStatus
            """)
    Optional<User> findByEmailAndAccountStatusForUpdate(
            @Param("email") String email,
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