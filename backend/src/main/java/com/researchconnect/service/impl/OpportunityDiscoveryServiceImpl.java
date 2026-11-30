package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDiscoveryPageResponse;
import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.entity.OpportunityFocusArea;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.OpportunityDiscoveryRepository;
import com.researchconnect.repository.OpportunityFocusAreaRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.OpportunityDiscoveryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OpportunityDiscoveryServiceImpl
        implements OpportunityDiscoveryService {

    private static final String DIU_INSTITUTION_CODE = "DIU";

    private static final int DEFAULT_PAGE_SIZE = 20;

    private static final int MAX_PAGE_SIZE = 50;

    private static final int MAX_SEARCH_LENGTH = 120;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private OpportunityDiscoveryRepository opportunityDiscoveryRepository;

    @Autowired
    private OpportunityRoleRepository opportunityRoleRepository;

    @Autowired
    private OpportunityFocusAreaRepository opportunityFocusAreaRepository;

    @Autowired
    private ResearcherProfileRepository researcherProfileRepository;


    // =====================================================
    // SEARCH CAMPUS OPPORTUNITIES
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityDiscoveryPageResponse searchOpportunities(
            UUID authenticatedViewerId,
            String keyword,
            String researchArea,
            OpportunityProjectStage projectStage,
            int page,
            int size
    ) {

        validatePagination(page, size);

        String normalizedKeyword =
                normalizeSearchTerm(keyword);

        String normalizedResearchArea =
                normalizeSearchTerm(researchArea);

        requireEligibleViewer(authenticatedViewerId);

        Pageable pageable =
                PageRequest.of(page, size);

        Page<ResearchOpportunity> opportunityPage =
                opportunityDiscoveryRepository.searchCampusOpportunities(

                        OpportunityStatus.OPEN,

                        OpportunityVisibility.CAMPUS,

                        OpportunityConfidentialityLevel.STANDARD,

                        AccountStatus.ACTIVE,

                        DIU_INSTITUTION_CODE,

                        AffiliationVerificationStatus.VERIFIED,

                        normalizedKeyword,

                        normalizedResearchArea,

                        projectStage,

                        pageable
                );

        List<OpportunityDiscoveryResponse> content =
                mapOpportunities(
                        opportunityPage.getContent()
                );

        return new OpportunityDiscoveryPageResponse(
                content,
                opportunityPage.getNumber(),
                opportunityPage.getSize(),
                opportunityPage.getTotalElements(),
                opportunityPage.getTotalPages(),
                opportunityPage.isFirst(),
                opportunityPage.isLast()
        );
    }


    // =====================================================
    // GET CAMPUS OPPORTUNITY DETAILS
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityDiscoveryResponse getOpportunityDetails(
            UUID authenticatedViewerId,
            UUID opportunityId
    ) {

        requireEligibleViewer(authenticatedViewerId);

        ResearchOpportunity opportunity =
                opportunityDiscoveryRepository
                        .findVisibleCampusOpportunityById(
                                opportunityId
                        )
                        .orElseThrow(
                                this::opportunityNotFound
                        );

        return mapOpportunities(
                List.of(opportunity)
        ).get(0);
    }


    // =====================================================
    // VIEWER ELIGIBILITY
    // =====================================================

    private void requireEligibleViewer(UUID viewerId) {

        User viewer =
                userRepository.findById(viewerId)
                        .orElseThrow(
                                ProfileFlowException::userNotFound
                        );

        if (viewer.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Only active accounts can use opportunity discovery."
            );
        }

        boolean hasVerifiedDiuAffiliation =
                affiliationRepository.existsCurrentVerifiedAffiliation(
                        viewerId,
                        DIU_INSTITUTION_CODE,
                        AffiliationVerificationStatus.VERIFIED
                );

        if (!hasVerifiedDiuAffiliation) {

            throw new AccessDeniedException(
                    "A current Admin-verified DIU affiliation is required "
                            + "to discover campus opportunities."
            );
        }
    }


    // =====================================================
    // BULK MAP OPPORTUNITIES
    // =====================================================

    private List<OpportunityDiscoveryResponse> mapOpportunities(
            List<ResearchOpportunity> opportunities
    ) {

        if (opportunities.isEmpty()) {
            return List.of();
        }

        List<UUID> opportunityIds =
                opportunities.stream()
                        .map(ResearchOpportunity::getId)
                        .toList();

        List<UUID> creatorIds =
                opportunities.stream()
                        .map(opportunity ->
                                opportunity.getCreator().getId()
                        )
                        .distinct()
                        .toList();

        // Bulk-load all recruitment roles.

        Map<UUID, List<OpportunityRole>> rolesByOpportunity =
                opportunityRoleRepository
                        .findAllForOpportunities(opportunityIds)
                        .stream()
                        .collect(
                                Collectors.groupingBy(
                                        role ->
                                                role.getOpportunity().getId(),
                                        HashMap::new,
                                        Collectors.toList()
                                )
                        );

        // Bulk-load all general and role-specific requirements.

        Map<UUID, List<OpportunityFocusArea>> focusAreasByOpportunity =
                opportunityFocusAreaRepository
                        .findAllForOpportunities(opportunityIds)
                        .stream()
                        .collect(
                                Collectors.groupingBy(
                                        focusArea ->
                                                focusArea.getOpportunity().getId(),
                                        HashMap::new,
                                        Collectors.toList()
                                )
                        );

        // Bulk-load creator profiles and user accounts.

        Map<UUID, ResearcherProfile> profilesByCreator =
                researcherProfileRepository
                        .findAllByUserIdIn(creatorIds)
                        .stream()
                        .collect(
                                Collectors.toMap(
                                        ResearcherProfile::getUserId,
                                        profile -> profile
                                )
                        );

        return opportunities.stream()
                .map(opportunity ->
                        toDiscoveryResponse(
                                opportunity,
                                rolesByOpportunity.getOrDefault(
                                        opportunity.getId(),
                                        List.of()
                                ),
                                focusAreasByOpportunity.getOrDefault(
                                        opportunity.getId(),
                                        List.of()
                                ),
                                profilesByCreator.get(
                                        opportunity.getCreator().getId()
                                )
                        )
                )
                .toList();
    }


    // =====================================================
    // CONVERT TO PRIVACY-SAFE RESPONSE
    // =====================================================

    private OpportunityDiscoveryResponse toDiscoveryResponse(
            ResearchOpportunity opportunity,
            List<OpportunityRole> roles,
            List<OpportunityFocusArea> focusAreas,
            ResearcherProfile creatorProfile
    ) {

        // Never expose private researcher profile identity
        // through opportunity discovery.

        OpportunityDiscoveryResponse.CreatorSummary creatorSummary;

        if (creatorProfile == null) {

            creatorSummary =
                    new OpportunityDiscoveryResponse.CreatorSummary(
                            "DIU Researcher",
                            null
                    );

        } else if (
                creatorProfile.getProfileVisibility()
                        == ProfileVisibility.PRIVATE
        ) {

            creatorSummary =
                    new OpportunityDiscoveryResponse.CreatorSummary(
                            "Private researcher",
                            null
                    );

        } else {

            creatorSummary =
                    new OpportunityDiscoveryResponse.CreatorSummary(
                            creatorProfile.getDisplayName(),
                            creatorProfile.getUser().getUsername()
                    );
        }


        // General requirements belong to the opportunity itself.

        List<OpportunityDiscoveryResponse.RequirementItem>
                generalRequirements =
                focusAreas.stream()
                        .filter(focusArea ->
                                focusArea.getOpportunityRole() == null
                        )
                        .map(this::toRequirementItem)
                        .toList();


        // Role-specific requirements stay attached to their roles.

        List<OpportunityDiscoveryResponse.RoleItem> roleItems =
                roles.stream()
                        .map(role -> {

                            List<OpportunityDiscoveryResponse.RequirementItem>
                                    roleRequirements =
                                    focusAreas.stream()
                                            .filter(focusArea ->
                                                    focusArea.getOpportunityRole() != null
                                                            && focusArea.getOpportunityRole()
                                                            .getId()
                                                            .equals(role.getId())
                                            )
                                            .map(this::toRequirementItem)
                                            .toList();

                            return new OpportunityDiscoveryResponse.RoleItem(

                                    role.getId(),

                                    role.getRoleName(),

                                    role.getDescription(),

                                    role.getResponsibilities(),

                                    role.getOpeningsTotal(),

                                    role.getFilledOpenings(),

                                    role.getDisplayOrder(),

                                    roleRequirements
                            );
                        })
                        .toList();


        return new OpportunityDiscoveryResponse(

                opportunity.getId(),

                opportunity.getTitle(),

                opportunity.getSummary(),

                opportunity.getAbstractText(),

                opportunity.getProblemStatement(),

                opportunity.getResearchArea(),

                opportunity.getProjectStage(),

                opportunity.getExpectedTasks(),

                opportunity.getExpectedDeliverables(),

                opportunity.getExpectedCommitmentHoursPerWeek(),

                opportunity.getDurationWeeks(),

                opportunity.getExpectedStartDate(),

                opportunity.getApplicationDeadlineAt(),

                opportunity.getCreditExpectations(),

                opportunity.getDataAccessRestrictions(),

                opportunity.getConfidentialityLevel(),

                opportunity.getPublishedAt(),

                creatorSummary,

                generalRequirements,

                roleItems
        );
    }


    private OpportunityDiscoveryResponse.RequirementItem
    toRequirementItem(OpportunityFocusArea focusArea) {

        UUID roleId =
                focusArea.getOpportunityRole() == null
                        ? null
                        : focusArea.getOpportunityRole().getId();

        return new OpportunityDiscoveryResponse.RequirementItem(

                focusArea.getId(),

                roleId,

                focusArea.getRequirementType(),

                focusArea.getName(),

                focusArea.getDisplayOrder()
        );
    }


    // =====================================================
    // PAGINATION VALIDATION
    // =====================================================

    private void validatePagination(
            int page,
            int size
    ) {

        if (page < 0
                || size < 1
                || size > MAX_PAGE_SIZE) {

            throw badRequest(
                    "Page must be non-negative and size must be between 1 and 50."
            );
        }
    }


    // =====================================================
    // NORMALIZE SEARCH INPUT
    // =====================================================

    private String normalizeSearchTerm(String suppliedValue) {

        if (suppliedValue == null) {
            return "";
        }

        String normalized =
                suppliedValue.strip();

        if (normalized.isEmpty()) {
            return "";
        }

        if (normalized.length() > MAX_SEARCH_LENGTH
                || normalized.chars().anyMatch(
                Character::isISOControl
        )) {

            throw badRequest(
                    "Search input must not exceed 120 characters "
                            + "or contain control characters."
            );
        }

        return normalized;
    }


    // =====================================================
    // ERROR HELPERS
    // =====================================================

    private ResponseStatusException badRequest(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }


    private ResponseStatusException opportunityNotFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Opportunity not found."
        );
    }
}