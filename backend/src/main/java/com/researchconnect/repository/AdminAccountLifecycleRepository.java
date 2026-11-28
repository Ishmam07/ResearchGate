package com.researchconnect.repository;

import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/**
 * Secure target lookup for administrative account lifecycle operations.
 *
 * Only Student/Faculty accounts without the ADMIN role
 * are eligible for lifecycle management.
 */
public interface AdminAccountLifecycleRepository
        extends Repository<User, UUID> {

    /**
     * Finds and locks an eligible Student/Faculty account.
     *
     * The caller must execute this method inside a transaction.
     * expectedStatus represents the exact state allowed for
     * the requested transition.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT target
            FROM User target
            WHERE target.id = :targetUserId
              AND target.accountStatus = :expectedStatus

              AND EXISTS (
                  SELECT researcherRole.user.id
                  FROM UserRole researcherRole
                  WHERE researcherRole.user.id = target.id
                    AND researcherRole.role.code IN (
                        'STUDENT',
                        'FACULTY'
                    )
              )

              AND NOT EXISTS (
                  SELECT adminRole.user.id
                  FROM UserRole adminRole
                  WHERE adminRole.user.id = target.id
                    AND adminRole.role.code = 'ADMIN'
              )
            """)
    Optional<User> findEligibleResearcherByIdForUpdate(
            @Param("targetUserId") UUID targetUserId,
            @Param("expectedStatus") AccountStatus expectedStatus
    );


    /**
     * Locks an eligible Student/Faculty account in any state from which
     * controlled pseudonymization is allowed. ADMIN and mixed-role accounts
     * are excluded by the query itself.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT target
            FROM User target
            WHERE target.id = :targetUserId
              AND target.accountStatus IN :eligibleStatuses
              AND EXISTS (
                  SELECT researcherRole.user.id
                  FROM UserRole researcherRole
                  WHERE researcherRole.user.id = target.id
                    AND researcherRole.role.code IN ('STUDENT', 'FACULTY')
              )
              AND NOT EXISTS (
                  SELECT adminRole.user.id
                  FROM UserRole adminRole
                  WHERE adminRole.user.id = target.id
                    AND adminRole.role.code = 'ADMIN'
              )
            """)
    Optional<User> findEligibleResearcherForDeletionByIdForUpdate(
            @Param("targetUserId") UUID targetUserId,
            @Param("eligibleStatuses") Collection<AccountStatus> eligibleStatuses
    );

    /**
     * Checks whether a user belongs to the researcher population, including
     * pseudonymized accounts, without exposing Admin or mixed-role accounts.
     */
    @Query("""
            SELECT CASE WHEN COUNT(target) > 0 THEN true ELSE false END
            FROM User target
            WHERE target.id = :targetUserId
              AND EXISTS (
                  SELECT researcherRole.user.id
                  FROM UserRole researcherRole
                  WHERE researcherRole.user.id = target.id
                    AND researcherRole.role.code IN ('STUDENT', 'FACULTY')
              )
              AND NOT EXISTS (
                  SELECT adminRole.user.id
                  FROM UserRole adminRole
                  WHERE adminRole.user.id = target.id
                    AND adminRole.role.code = 'ADMIN'
              )
            """)
    boolean existsEligibleResearcherById(
            @Param("targetUserId") UUID targetUserId
    );
}
