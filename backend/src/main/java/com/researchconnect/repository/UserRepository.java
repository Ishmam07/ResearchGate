package com.researchconnect.repository;

import com.researchconnect.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    boolean existsByUsernameIgnoreCase(String username);

    Optional<User> findByUsernameIgnoreCase(String username);

    @Query("""
            SELECT account.credentialVersion

            FROM User account
            WHERE account.id = :userId
            """)
    Optional<Long> findCredentialVersionById(
            @Param("userId") UUID userId
    );
}