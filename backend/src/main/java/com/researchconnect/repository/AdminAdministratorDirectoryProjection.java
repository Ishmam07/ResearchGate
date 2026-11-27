package com.researchconnect.repository;

import com.researchconnect.enums.AccountStatus;

import java.time.Instant;
import java.util.UUID;

/** Read-only projection for the separate Admin directory. */
public interface AdminAdministratorDirectoryProjection {

    UUID getUserId();

    String getUsername();

    String getEmail();

    String getDisplayName();

    AccountStatus getAccountStatus();

    Instant getEmailVerifiedAt();

    Instant getRegisteredAt();

    Instant getLastLoginAt();

    Instant getAdminRoleGrantedAt();
}
