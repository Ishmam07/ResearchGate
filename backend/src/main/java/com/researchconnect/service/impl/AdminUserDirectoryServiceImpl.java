package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminAdministratorDirectoryItem;
import com.researchconnect.dto.AdminAdministratorDirectoryResponse;
import com.researchconnect.dto.AdminUserAffiliationSummary;
import com.researchconnect.dto.AdminUserDetailsResponse;
import com.researchconnect.dto.AdminUserDirectoryItem;
import com.researchconnect.dto.AdminUserDirectoryResponse;
import com.researchconnect.dto.AdminUserProfileSummary;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.repository.AdminAdministratorDirectoryProjection;
import com.researchconnect.repository.AdminUserDirectoryRepository;
import com.researchconnect.repository.AdminUserDirectoryProjection;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.AdminAuthorizationService;
import com.researchconnect.service.AdminUserDirectoryService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class AdminUserDirectoryServiceImpl
        implements AdminUserDirectoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final int MAX_QUERY_LENGTH = 100;

    private static final String ADMIN_ROLE = "ADMIN";

    private static final String STUDENT_ROLE = "STUDENT";

    private static final String FACULTY_ROLE = "FACULTY";

    private final AdminAuthorizationService adminAuthorizationService;

    private final UserRepository userRepository;

    private final AdminUserDirectoryRepository adminUserDirectoryRepository;

    private final UserRoleRepository userRoleRepository;

    private final ResearcherProfileRepository researcherProfileRepository;

    private final AffiliationRepository affiliationRepository;

    public AdminUserDirectoryServiceImpl(
            AdminAuthorizationService adminAuthorizationService,
            UserRepository userRepository,
            AdminUserDirectoryRepository adminUserDirectoryRepository,
            UserRoleRepository userRoleRepository,
            ResearcherProfileRepository researcherProfileRepository,
            AffiliationRepository affiliationRepository
    ) {
        this.adminAuthorizationService = adminAuthorizationService;
        this.userRepository = userRepository;
        this.adminUserDirectoryRepository = adminUserDirectoryRepository;
        this.userRoleRepository = userRoleRepository;
        this.researcherProfileRepository = researcherProfileRepository;
        this.affiliationRepository = affiliationRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserDirectoryResponse getResearcherDirectory(
            UUID authenticatedAdminId,
            AccountType accountType,
            String query,
            AccountStatus accountStatus,
            AffiliationVerificationStatus verificationStatus,
            int page,
            int size
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);
        validatePagination(page, size);

        if (accountType == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "accountType must be STUDENT or FACULTY."
            );
        }

        String normalizedQuery = normalizeQuery(query);
        AffiliationType affiliationType =
                AffiliationType.valueOf(accountType.name());

        Pageable pageable = PageRequest.of(page, size);

        Page<AdminUserDirectoryProjection> result =
                adminUserDirectoryRepository.findAdminUserDirectory(
                        accountType.name(),
                        affiliationType,
                        accountStatus,
                        verificationStatus,
                        normalizedQuery,
                        pageable
                );

        List<AdminUserDirectoryItem> items = result.getContent()
                .stream()
                .map(row -> new AdminUserDirectoryItem(
                        row.getUserId(),
                        row.getUsername(),
                        row.getEmail(),
                        firstNonBlank(row.getDisplayName(), row.getUsername()),
                        accountType,
                        row.getAccountStatus(),
                        row.getDepartmentName(),
                        row.getProgramName(),
                        row.getAffiliationVerificationStatus(),
                        row.getEmailVerifiedAt(),
                        row.getRegisteredAt(),
                        row.getLastLoginAt()
                ))
                .toList();

        return new AdminUserDirectoryResponse(
                items,
                accountType,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AdminUserDetailsResponse getResearcherDetails(
            UUID authenticatedAdminId,
            UUID targetUserId
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> researcherAccountNotFound());

        // Pseudonymized tombstones are available only through the dedicated
        // lifecycle audit endpoint, not through ordinary researcher details.
        if (target.getAccountStatus() == AccountStatus.DELETED) {
            throw researcherAccountNotFound();
        }

        List<UserRole> roleAssignments =
                userRoleRepository.findAllByUser_Id(targetUserId);

        List<String> roles = roleAssignments.stream()
                .map(UserRole::getRole)
                .map(role -> role.getCode())
                .sorted()
                .toList();

        boolean hasAdminRole = roles.contains(ADMIN_ROLE);
        boolean hasResearcherRole = roles.contains(STUDENT_ROLE)
                || roles.contains(FACULTY_ROLE);

        // Admin accounts are intentionally inaccessible through the
        // Student/Faculty details endpoint, even if a user has mixed roles.
        if (hasAdminRole || !hasResearcherRole) {
            throw researcherAccountNotFound();
        }

        AdminUserProfileSummary profileSummary =
                researcherProfileRepository.findById(targetUserId)
                        .map(this::toProfileSummary)
                        .orElse(null);

        List<AdminUserAffiliationSummary> affiliations =
                affiliationRepository
                        .findAllByUser_IdOrderByCreatedAtDesc(targetUserId)
                        .stream()
                        .map(this::toAffiliationSummary)
                        .toList();

        return new AdminUserDetailsResponse(
                target.getId(),
                target.getUsername(),
                target.getEmail(),
                target.getAccountStatus(),
                target.getEmailVerifiedAt(),
                target.getCreatedAt(),
                target.getUpdatedAt(),
                target.getLastLoginAt(),
                roles,
                profileSummary,
                affiliations
        );
    }

    @Override
    @Transactional(readOnly = true)
    public AdminAdministratorDirectoryResponse getAdministratorDirectory(
            UUID authenticatedAdminId,
            String query,
            AccountStatus accountStatus,
            int page,
            int size
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);
        validatePagination(page, size);

        String normalizedQuery = normalizeQuery(query);
        Pageable pageable = PageRequest.of(page, size);

        Page<AdminAdministratorDirectoryProjection> result =
                adminUserDirectoryRepository.findAdminAdministratorDirectory(
                        accountStatus,
                        normalizedQuery,
                        pageable
                );

        List<AdminAdministratorDirectoryItem> items = result.getContent()
                .stream()
                .map(row -> new AdminAdministratorDirectoryItem(
                        row.getUserId(),
                        row.getUsername(),
                        row.getEmail(),
                        firstNonBlank(row.getDisplayName(), row.getUsername()),
                        row.getAccountStatus(),
                        row.getEmailVerifiedAt(),
                        row.getRegisteredAt(),
                        row.getLastLoginAt(),
                        row.getAdminRoleGrantedAt()
                ))
                .toList();

        return new AdminAdministratorDirectoryResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast(),
                result.hasNext()
        );
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100."
            );
        }
    }

    private String normalizeQuery(String query) {
        // Always bind a non-null String to the repository query. PostgreSQL can
        // otherwise infer an untyped null parameter as BYTEA inside LOWER(:query).
        // An empty search term becomes LIKE '%%' and therefore disables text filtering.
        if (query == null || query.isBlank()) {
            return "";
        }

        String normalized = query.trim();

        if (normalized.length() > MAX_QUERY_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Search query must not exceed 100 characters."
            );
        }

        return normalized;
    }

    private String firstNonBlank(String preferred, String fallback) {
        if (preferred == null || preferred.isBlank()) {
            return fallback;
        }
        return preferred;
    }

    private AdminUserProfileSummary toProfileSummary(
            ResearcherProfile profile
    ) {
        return new AdminUserProfileSummary(
                profile.getDisplayName(),
                profile.getBiography(),
                profile.getProfileVisibility(),
                profile.getUpdatedAt()
        );
    }

    private AdminUserAffiliationSummary toAffiliationSummary(
            Affiliation affiliation
    ) {
        return new AdminUserAffiliationSummary(
                affiliation.getId(),
                affiliation.getInstitutionCode(),
                affiliation.getInstitutionName(),
                affiliation.getDepartmentName(),
                affiliation.getProgramName(),
                affiliation.getAffiliationType(),
                affiliation.getVerificationStatus(),
                affiliation.isCurrent(),
                affiliation.getSubmittedAt(),
                affiliation.getVerifiedAt()
        );
    }

    private ResponseStatusException researcherAccountNotFound() {
        // Hide whether a target is an Admin account from this endpoint.
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Student or Faculty account was not found."
        );
    }
}
