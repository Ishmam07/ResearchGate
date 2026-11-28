package com.researchconnect.repository;

import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

/**
 * Read-only query surface for the Admin account directories.
 * No save/delete methods are exposed by this repository.
 */
public interface AdminUserDirectoryRepository
        extends Repository<User, UUID> {

    @Query(
            value = """
                    SELECT
                        account.id AS userId,
                        account.username AS username,
                        account.email AS email,
                        profile.displayName AS displayName,
                        account.accountStatus AS accountStatus,
                        affiliation.departmentName AS departmentName,
                        affiliation.programName AS programName,
                        affiliation.verificationStatus AS affiliationVerificationStatus,
                        account.emailVerifiedAt AS emailVerifiedAt,
                        account.createdAt AS registeredAt,
                        account.lastLoginAt AS lastLoginAt
                    FROM User account
                    JOIN UserRole selectedRole
                      ON selectedRole.user.id = account.id
                    LEFT JOIN ResearcherProfile profile
                      ON profile.userId = account.id
                    LEFT JOIN Affiliation affiliation
                      ON affiliation.user.id = account.id
                     AND affiliation.affiliationType = :affiliationType
                     AND affiliation.isCurrent = true
                    WHERE selectedRole.role.code = :roleCode
                      AND account.accountStatus <> com.researchconnect.enums.AccountStatus.DELETED
                      AND NOT EXISTS (
                          SELECT adminRole.user.id
                          FROM UserRole adminRole
                          WHERE adminRole.user.id = account.id
                            AND adminRole.role.code = 'ADMIN'
                      )
                      AND (:accountStatus IS NULL
                           OR account.accountStatus = :accountStatus)
                      AND (:verificationStatus IS NULL
                           OR affiliation.verificationStatus = :verificationStatus)
                      AND (
                          LOWER(account.username) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(account.email) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(profile.displayName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(affiliation.departmentName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(affiliation.programName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                      )
                    ORDER BY account.createdAt DESC, account.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT account.id)
                    FROM User account
                    JOIN UserRole selectedRole
                      ON selectedRole.user.id = account.id
                    LEFT JOIN ResearcherProfile profile
                      ON profile.userId = account.id
                    LEFT JOIN Affiliation affiliation
                      ON affiliation.user.id = account.id
                     AND affiliation.affiliationType = :affiliationType
                     AND affiliation.isCurrent = true
                    WHERE selectedRole.role.code = :roleCode
                      AND account.accountStatus <> com.researchconnect.enums.AccountStatus.DELETED
                      AND NOT EXISTS (
                          SELECT adminRole.user.id
                          FROM UserRole adminRole
                          WHERE adminRole.user.id = account.id
                            AND adminRole.role.code = 'ADMIN'
                      )
                      AND (:accountStatus IS NULL
                           OR account.accountStatus = :accountStatus)
                      AND (:verificationStatus IS NULL
                           OR affiliation.verificationStatus = :verificationStatus)
                      AND (
                          LOWER(account.username) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(account.email) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(profile.displayName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(affiliation.departmentName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(affiliation.programName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                      )
                    """
    )
    Page<AdminUserDirectoryProjection> findAdminUserDirectory(
            @Param("roleCode") String roleCode,
            @Param("affiliationType") AffiliationType affiliationType,
            @Param("accountStatus") AccountStatus accountStatus,
            @Param("verificationStatus") AffiliationVerificationStatus verificationStatus,
            @Param("query") String query,
            Pageable pageable
    );

    @Query(
            value = """
                    SELECT
                        account.id AS userId,
                        account.username AS username,
                        account.email AS email,
                        profile.displayName AS displayName,
                        account.accountStatus AS accountStatus,
                        account.emailVerifiedAt AS emailVerifiedAt,
                        account.createdAt AS registeredAt,
                        account.lastLoginAt AS lastLoginAt,
                        adminRole.grantedAt AS adminRoleGrantedAt
                    FROM User account
                    JOIN UserRole adminRole
                      ON adminRole.user.id = account.id
                    LEFT JOIN ResearcherProfile profile
                      ON profile.userId = account.id
                    WHERE adminRole.role.code = 'ADMIN'
                      AND (:accountStatus IS NULL
                           OR account.accountStatus = :accountStatus)
                      AND (
                          LOWER(account.username) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(account.email) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(profile.displayName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                      )
                    ORDER BY account.createdAt DESC, account.id ASC
                    """,
            countQuery = """
                    SELECT COUNT(DISTINCT account.id)
                    FROM User account
                    JOIN UserRole adminRole
                      ON adminRole.user.id = account.id
                    LEFT JOIN ResearcherProfile profile
                      ON profile.userId = account.id
                    WHERE adminRole.role.code = 'ADMIN'
                      AND (:accountStatus IS NULL
                           OR account.accountStatus = :accountStatus)
                      AND (
                          LOWER(account.username) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(account.email) LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                          OR LOWER(COALESCE(profile.displayName, ''))
                             LIKE CONCAT(CONCAT('%', LOWER(:query)), '%')
                      )
                    """
    )
    Page<AdminAdministratorDirectoryProjection> findAdminAdministratorDirectory(
            @Param("accountStatus") AccountStatus accountStatus,
            @Param("query") String query,
            Pageable pageable
    );
}
