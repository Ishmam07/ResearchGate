package com.researchconnect.service;

import com.researchconnect.dto.AdminAdministratorDirectoryResponse;
import com.researchconnect.dto.AdminUserDetailsResponse;
import com.researchconnect.dto.AdminUserDirectoryResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationVerificationStatus;

import java.util.UUID;

public interface AdminUserDirectoryService {

    AdminUserDirectoryResponse getResearcherDirectory(
            UUID authenticatedAdminId,
            AccountType accountType,
            String query,
            AccountStatus accountStatus,
            AffiliationVerificationStatus verificationStatus,
            int page,
            int size
    );

    AdminUserDetailsResponse getResearcherDetails(
            UUID authenticatedAdminId,
            UUID targetUserId
    );

    AdminAdministratorDirectoryResponse getAdministratorDirectory(
            UUID authenticatedAdminId,
            String query,
            AccountStatus accountStatus,
            int page,
            int size
    );
}
