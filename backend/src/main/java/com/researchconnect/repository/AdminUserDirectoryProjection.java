package com.researchconnect.repository;

import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-only projection used by the Admin Student/Faculty directory.
 * It deliberately contains no credential or private-document fields.
 */
public interface AdminUserDirectoryProjection {

    UUID getUserId();

    String getUsername();

    String getEmail();

    String getDisplayName();

    AccountStatus getAccountStatus();

    String getDepartmentName();

    String getProgramName();

    AffiliationVerificationStatus getAffiliationVerificationStatus();

    Instant getEmailVerifiedAt();

    Instant getRegisteredAt();

    Instant getLastLoginAt();
}
