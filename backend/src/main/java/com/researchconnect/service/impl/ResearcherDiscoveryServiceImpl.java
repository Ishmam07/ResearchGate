package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.ResearcherProfileFocusArea;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearcherProfileFocusAreaRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.ResearcherDiscoveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ResearcherDiscoveryServiceImpl
        implements ResearcherDiscoveryService {

    private static final String DIU_INSTITUTION_CODE = "DIU";

    private static final int DEFAULT_PAGE_SIZE = 20;

    private static final int MAX_PAGE_SIZE = 50;

    private static final int MAX_SEARCH_LENGTH = 120;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private ResearcherProfileRepository researcherProfileRepository;

    @Autowired
    private ResearcherProfileFocusAreaRepository
            researcherProfileFocusAreaRepository;

    // ==========================================
    // GET A DISCOVERABLE RESEARCHER
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public ResearcherDiscoveryResponse getResearcherDetails(
            UUID authenticatedViewerId,
            UUID researcherUserId
    ) {
        userRepository.findById(authenticatedViewerId)
                .filter(user -> user.getAccountStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException(
                        "Only active accounts can use researcher discovery."
                ));

        boolean viewerHasVerifiedDiuAffiliation =
                affiliationRepository.existsCurrentVerifiedAffiliation(
                        authenticatedViewerId,
                        DIU_INSTITUTION_CODE,
                        AffiliationVerificationStatus.VERIFIED
                );

        ResearcherProfile visibleProfile = researcherProfileRepository.findVisibleResearcherByUserId(
                researcherUserId,
                AccountStatus.ACTIVE,
                ProfileVisibility.PUBLIC,
                ProfileVisibility.CAMPUS,
                viewerHasVerifiedDiuAffiliation,
                DIU_INSTITUTION_CODE,
                AffiliationVerificationStatus.VERIFIED
        ).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Researcher not found."
        ));

        Map<UUID, List<ResearcherDiscoveryResponse.FocusArea>> focusAreas =
                loadFocusAreas(List.of(researcherUserId));
        return toDiscoveryResponse(visibleProfile, focusAreas);
    }

    // ==========================================
    // SEARCH RESEARCHERS
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public ResearcherDiscoveryPageResponse searchResearchers(
            UUID authenticatedViewerId,
            String keyword,
            ResearchFocusCategory focusCategory,
            String focusName,
            int page,
            int size
    ) {

        // 1. Validate pagination.

        validatePagination(page, size);

        // 2. Normalize search inputs.

        String normalizedKeyword =
                normalizeSearchTerm(keyword);

        String normalizedFocusName =
                normalizeSearchTerm(focusName);

        // 3. Load authenticated viewer.

        User viewer = userRepository.findById(authenticatedViewerId)
                .orElseThrow(
                        ProfileFlowException::userNotFound
                );

        // 4. Only active accounts can use discovery.

        if (viewer.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Only active accounts can use researcher discovery."
            );
        }

        // 5. Determine whether the viewer has a currently
        // verified Daffodil International University affiliation.

        boolean viewerHasVerifiedDiuAffiliation =
                affiliationRepository.existsCurrentVerifiedAffiliation(
                        authenticatedViewerId,
                        DIU_INSTITUTION_CODE,
                        AffiliationVerificationStatus.VERIFIED
                );

        // 6. Create pagination request.

        Pageable pageable = PageRequest.of(page, size);

        // 7. Execute visibility-aware researcher search.

        Page<ResearcherProfile> researcherPage =
                researcherProfileRepository.searchVisibleResearchers(

                        AccountStatus.ACTIVE,

                        ProfileVisibility.PUBLIC,

                        ProfileVisibility.CAMPUS,

                        viewerHasVerifiedDiuAffiliation,

                        DIU_INSTITUTION_CODE,

                        AffiliationVerificationStatus.VERIFIED,

                        normalizedKeyword,

                        focusCategory,

                        normalizedFocusName,

                        pageable
                );

        // 8. Collect researcher IDs from the current page.

        List<UUID> researcherIds =
                researcherPage.getContent()
                        .stream()
                        .map(ResearcherProfile::getUserId)
                        .toList();

        // 9. Bulk-load focus areas.
        // Skip the query when the current page is empty.

        Map<UUID, List<ResearcherDiscoveryResponse.FocusArea>>
                focusAreasByResearcher =
                loadFocusAreas(researcherIds);

        // 10. Build privacy-safe researcher responses.

        List<ResearcherDiscoveryResponse> content =
                researcherPage.getContent()
                        .stream()
                        .map(profile -> toDiscoveryResponse(
                                profile,
                                focusAreasByResearcher
                        ))
                        .toList();

        // 11. Return paginated response.

        return new ResearcherDiscoveryPageResponse(
                content,
                researcherPage.getNumber(),
                researcherPage.getSize(),
                researcherPage.getTotalElements(),
                researcherPage.getTotalPages(),
                researcherPage.isFirst(),
                researcherPage.isLast()
        );
    }

    // ==========================================
    // VALIDATE PAGINATION
    // ==========================================

    private void validatePagination(
            int page,
            int size
    ) {

        if (page < 0
                || size < 1
                || size > MAX_PAGE_SIZE) {

            throw ProfileFlowException.invalidProfileInput();
        }
    }

    // ==========================================
// NORMALIZE SEARCH INPUT
// ==========================================

    private String normalizeSearchTerm(
            String suppliedValue
    ) {

        // Missing search input becomes an empty string.
        // Repository uses empty strings instead of null
        // to avoid PostgreSQL parameter type inference issues.

        if (suppliedValue == null) {
            return "";
        }

        String normalized = suppliedValue.strip();

        // Empty search terms are treated as absent filters.

        if (normalized.isEmpty()) {
            return "";
        }

        if (normalized.length() > MAX_SEARCH_LENGTH
                || normalized.chars().anyMatch(
                Character::isISOControl
        )) {

            throw ProfileFlowException.invalidProfileInput();
        }

        return normalized;
    }

    // ==========================================
    // BULK LOAD RESEARCHER FOCUS AREAS
    // ==========================================

    private Map<UUID, List<ResearcherDiscoveryResponse.FocusArea>>
    loadFocusAreas(
            List<UUID> researcherIds
    ) {

        Map<UUID, List<ResearcherDiscoveryResponse.FocusArea>>
                result = new HashMap<>();

        if (researcherIds.isEmpty()) {
            return result;
        }

        List<ResearcherProfileFocusArea> focusAreas =
                researcherProfileFocusAreaRepository
                        .findAllForResearcherProfiles(researcherIds);

        for (ResearcherProfileFocusArea focusArea : focusAreas) {

            UUID researcherId =
                    focusArea.getResearcherProfile().getUserId();

            ResearcherDiscoveryResponse.FocusArea response =
                    new ResearcherDiscoveryResponse.FocusArea(
                            focusArea.getCategory(),
                            focusArea.getName()
                    );

            result.computeIfAbsent(
                    researcherId,
                    ignored -> new ArrayList<>()
            ).add(response);
        }

        return result;
    }

    // ==========================================
    // CONVERT PROFILE TO DISCOVERY RESPONSE
    // ==========================================

    private ResearcherDiscoveryResponse toDiscoveryResponse(
            ResearcherProfile profile,
            Map<UUID, List<ResearcherDiscoveryResponse.FocusArea>>
                    focusAreasByResearcher
    ) {

        List<ResearcherDiscoveryResponse.FocusArea> focusAreas =
                focusAreasByResearcher.getOrDefault(
                        profile.getUserId(),
                        List.of()
                );

        return new ResearcherDiscoveryResponse(

                profile.getUserId(),

                profile.getUser().getUsername(),

                profile.getDisplayName(),

                profile.getBiography(),

                focusAreas,

                profile.getUpdatedAt()
        );
    }
}