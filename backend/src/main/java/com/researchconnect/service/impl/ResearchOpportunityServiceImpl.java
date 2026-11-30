package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.dto.OpportunityRequirementRequest;
import com.researchconnect.dto.OpportunityRoleRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityFocusArea;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityRequirementType;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.ResearchOpportunityService;
import jakarta.persistence.EntityManager;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.researchconnect.enums.AffiliationVerificationStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ResearchOpportunityServiceImpl
        implements ResearchOpportunityService {

    private static final String DIU_INSTITUTION_CODE = "DIU";

    private static final Set<String> PATCHABLE_FIELDS = Set.of(
            "title",
            "summary",
            "abstractText",
            "problemStatement",
            "researchArea",
            "projectStage",
            "expectedTasks",
            "expectedDeliverables",
            "expectedCommitmentHoursPerWeek",
            "durationWeeks",
            "expectedStartDate",
            "applicationDeadlineAt",
            "creditExpectations",
            "dataAccessRestrictions",
            "confidentialityLevel",
            "visibility",
            "roles",
            "requirements"
    );

    private static final Set<String> ROLE_PATCH_FIELDS = Set.of(
            "roleName",
            "description",
            "responsibilities",
            "openingsTotal",
            "displayOrder",
            "requirements"
    );

    private static final Set<String> REQUIREMENT_PATCH_FIELDS = Set.of(
            "requirementType",
            "name",
            "displayOrder"
    );

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private ResearchOpportunityRepository researchOpportunityRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Validator validator;


    // =====================================================
    // CREATE DRAFT
    // =====================================================

    @Override
    @Transactional
    public OpportunityDraftResponse createDraft(
            UUID authenticatedUserId,
            OpportunityDraftRequest request
    ) {

        CreatorContext creatorContext =
                requireEligibleCreatorForUpdate(
                        authenticatedUserId,
                        request.affiliationId()
                );

        validateDraftCollections(request);

        ResearchOpportunity opportunity =
                new ResearchOpportunity();

        opportunity.setCreator(creatorContext.user());

        opportunity.setCreatorAffiliation(
                creatorContext.affiliation()
        );

        applyDraftFields(opportunity, request);

        opportunity.setStatus(OpportunityStatus.DRAFT);
        opportunity.setPublishedAt(null);

        replaceChildren(opportunity, request, false);

        ResearchOpportunity savedOpportunity =
                researchOpportunityRepository.saveAndFlush(
                        opportunity
                );

        return toResponse(savedOpportunity);
    }


    // =====================================================
    // GET MY DRAFT
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityDraftResponse getMyDraft(
            UUID authenticatedUserId,
            UUID opportunityId
    ) {

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findByIdAndCreator_Id(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        if (opportunity.getStatus() != OpportunityStatus.DRAFT) {
            throw draftNotFound();
        }

        requireEligibleCreatorForRead(
                authenticatedUserId,
                opportunity.getCreatorAffiliation().getId()
        );

        return toResponse(opportunity);
    }


    // =====================================================
    // FULL UPDATE MY DRAFT
    // =====================================================

    @Override
    @Transactional
    public OpportunityDraftResponse updateDraft(
            UUID authenticatedUserId,
            UUID opportunityId,
            OpportunityDraftRequest request
    ) {

        CreatorContext creatorContext =
                requireEligibleCreatorForUpdate(
                        authenticatedUserId,
                        request.affiliationId()
                );

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findOwnedByIdForUpdate(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        ensureDraft(opportunity);

        UUID existingAffiliationId =
                opportunity.getCreatorAffiliation().getId();

        if (!existingAffiliationId.equals(
                creatorContext.affiliation().getId()
        )) {

            throw new AccessDeniedException(
                    "The original opportunity affiliation cannot be changed."
            );
        }

        validateDraftCollections(request);

        applyDraftFields(opportunity, request);

        replaceChildren(opportunity, request, true);

        ResearchOpportunity savedOpportunity =
                researchOpportunityRepository.saveAndFlush(
                        opportunity
                );

        return toResponse(savedOpportunity);
    }


    // =====================================================
    // PARTIAL UPDATE MY DRAFT
    // =====================================================

    @Override
    @Transactional
    public OpportunityDraftResponse patchDraft(
            UUID authenticatedUserId,
            UUID opportunityId,
            Map<String, Object> changes
    ) {

        if (changes == null || changes.isEmpty()) {
            throw badRequest("At least one field must be supplied.");
        }

        rejectUnknownPatchFields(changes);

        ResearchOpportunity preliminary =
                researchOpportunityRepository
                        .findByIdAndCreator_Id(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        UUID affiliationId =
                preliminary.getCreatorAffiliation().getId();

        // Lock order: User -> Affiliation -> Opportunity.

        requireEligibleCreatorForUpdate(
                authenticatedUserId,
                affiliationId
        );

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findOwnedByIdForUpdate(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        ensureDraft(opportunity);

        boolean rolesPresent =
                changes.containsKey("roles");

        boolean requirementsPresent =
                changes.containsKey("requirements");

        List<OpportunityRoleRequest> roleRequests =
                rolesPresent
                        ? parsePatchRoles(changes.get("roles"))
                        : null;

        List<OpportunityRequirementRequest> generalRequirements =
                requirementsPresent
                        ? parsePatchRequirements(
                        changes.get("requirements"),
                        "requirements",
                        100
                )
                        : null;

        validatePatchCollections(
                roleRequests,
                generalRequirements
        );

        applyPatchScalarFields(
                opportunity,
                changes
        );

        applyPatchCollections(
                opportunity,
                rolesPresent,
                roleRequests,
                requirementsPresent,
                generalRequirements
        );

        ResearchOpportunity savedOpportunity =
                researchOpportunityRepository.saveAndFlush(
                        opportunity
                );

        return toResponse(savedOpportunity);
    }


    // =====================================================
// PUBLISH DRAFT
// =====================================================

    @Override
    @Transactional
    public OpportunityDraftResponse publishDraft(
            UUID authenticatedUserId,
            UUID opportunityId
    ) {

        // First locate the creator-owned opportunity.
        // Do not lock opportunity before User and Affiliation.

        ResearchOpportunity preliminary =
                researchOpportunityRepository
                        .findByIdAndCreator_Id(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        UUID selectedAffiliationId =
                preliminary.getCreatorAffiliation().getId();

        // Lock order: User -> Affiliation -> Opportunity.

        CreatorContext creatorContext =
                requireEligibleCreatorForUpdate(
                        authenticatedUserId,
                        selectedAffiliationId
                );

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findOwnedByIdForUpdate(
                                opportunityId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::draftNotFound);

        ensureDraft(opportunity);

        // Confirm the exact selected affiliation has not changed.

        if (!opportunity.getCreatorAffiliation().getId().equals(
                creatorContext.affiliation().getId()
        )) {

            throw new AccessDeniedException(
                    "The opportunity's original affiliation does not match."
            );
        }

        // Validate publication fields before changing status.

        validatePublicationRequirements(opportunity);

        // Verify this exact affiliation, not another affiliation
        // owned by the same user.

        boolean affiliationVerified =
                affiliationRepository
                        .existsCurrentVerifiedAffiliationById(
                                selectedAffiliationId,
                                authenticatedUserId,
                                DIU_INSTITUTION_CODE,
                                AffiliationVerificationStatus.VERIFIED
                        );

        if (!affiliationVerified) {

            throw new AccessDeniedException(
                    "The selected DIU affiliation must be verified "
                            + "by an Administrator before publishing."
            );
        }

        // Publish atomically.

        Instant publicationTime = Instant.now();

        opportunity.setPublishedAt(publicationTime);
        opportunity.setStatus(OpportunityStatus.OPEN);

        ResearchOpportunity savedOpportunity =
                researchOpportunityRepository.saveAndFlush(
                        opportunity
                );

        return toResponse(savedOpportunity);
    }


// =====================================================
// PUBLICATION REQUIREMENTS
// =====================================================

    private void validatePublicationRequirements(
            ResearchOpportunity opportunity
    ) {

        String summary = opportunity.getSummary();

        if (summary == null
                || summary.trim().length() < 20
                || summary.trim().length() > 600) {

            throw badRequest(
                    "A summary containing 20 to 600 characters "
                            + "is required before publishing."
            );
        }

        String researchArea = opportunity.getResearchArea();

        if (researchArea == null
                || researchArea.trim().length() < 2
                || researchArea.trim().length() > 150) {

            throw badRequest(
                    "A valid research area is required before publishing."
            );
        }

        if (opportunity.getProjectStage() == null) {

            throw badRequest(
                    "Project stage is required before publishing."
            );
        }

        Instant deadline = opportunity.getApplicationDeadlineAt();

        if (deadline == null) {

            throw badRequest(
                    "Application deadline is required before publishing."
            );
        }

        if (!deadline.isAfter(Instant.now())) {

            throw badRequest(
                    "Application deadline must be in the future."
            );
        }
    }


    // =====================================================
    // DRAFT STATUS CHECK
    // =====================================================

    private void ensureDraft(ResearchOpportunity opportunity) {

        if (opportunity.getStatus() != OpportunityStatus.DRAFT) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only a DRAFT opportunity can be edited."
            );
        }
    }


    // =====================================================
    // CREATOR AUTHORIZATION
    // =====================================================

    private CreatorContext requireEligibleCreatorForUpdate(
            UUID authenticatedUserId,
            UUID affiliationId
    ) {

        User user =
                userRepository
                        .findByIdAndAccountStatusForUpdate(
                                authenticatedUserId,
                                AccountStatus.ACTIVE
                        )
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "An active Student or Faculty account is required."
                                )
                        );

        validateResearcherRole(authenticatedUserId);

        Affiliation affiliation =
                affiliationRepository
                        .findCurrentOwnedByIdForUpdate(
                                affiliationId,
                                authenticatedUserId
                        )
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "A current owned DIU affiliation is required."
                                )
                        );

        validateAffiliationEligibility(
                authenticatedUserId,
                affiliation
        );

        return new CreatorContext(user, affiliation);
    }


    private void requireEligibleCreatorForRead(
            UUID authenticatedUserId,
            UUID affiliationId
    ) {

        User user =
                userRepository.findById(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::userNotFound
                        );

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new AccessDeniedException(
                    "Only active accounts can access opportunity drafts."
            );
        }

        validateResearcherRole(authenticatedUserId);

        Affiliation affiliation =
                affiliationRepository.findById(affiliationId)
                        .orElseThrow(this::draftNotFound);

        if (!affiliation.getUser().getId().equals(
                authenticatedUserId
        ) || !affiliation.isCurrent()) {

            throw draftNotFound();
        }

        validateAffiliationEligibility(
                authenticatedUserId,
                affiliation
        );
    }


    private void validateResearcherRole(UUID userId) {

        boolean hasAdminRole =
                userRoleRepository
                        .existsByUser_IdAndRole_Code(
                                userId,
                                "ADMIN"
                        );

        if (hasAdminRole) {

            throw new AccessDeniedException(
                    "Administrator accounts cannot create researcher opportunities."
            );
        }

        boolean hasStudentRole =
                userRoleRepository
                        .existsByUser_IdAndRole_Code(
                                userId,
                                "STUDENT"
                        );

        boolean hasFacultyRole =
                userRoleRepository
                        .existsByUser_IdAndRole_Code(
                                userId,
                                "FACULTY"
                        );

        if (!hasStudentRole && !hasFacultyRole) {

            throw new AccessDeniedException(
                    "Only Student and Faculty accounts can create opportunities."
            );
        }
    }


    private void validateAffiliationEligibility(
            UUID userId,
            Affiliation affiliation
    ) {

        if (!DIU_INSTITUTION_CODE.equals(
                affiliation.getInstitutionCode()
        )) {

            throw new AccessDeniedException(
                    "Only DIU affiliations can be used for research opportunities."
            );
        }

        AffiliationType affiliationType =
                affiliation.getAffiliationType();

        boolean roleMatchesAffiliation =
                (
                        affiliationType == AffiliationType.STUDENT
                                && userRoleRepository
                                .existsByUser_IdAndRole_Code(
                                        userId,
                                        "STUDENT"
                                )
                )
                        ||
                        (
                                affiliationType == AffiliationType.FACULTY
                                        && userRoleRepository
                                        .existsByUser_IdAndRole_Code(
                                                userId,
                                                "FACULTY"
                                        )
                        );

        if (!roleMatchesAffiliation) {

            throw new AccessDeniedException(
                    "The selected affiliation does not match the account's researcher role."
            );
        }

        // Draft creation intentionally does not require VERIFIED.
        // Publication will enforce Admin-reviewed verification.
    }


    // =====================================================
    // APPLY FULL DRAFT FIELDS
    // =====================================================

    private void applyDraftFields(
            ResearchOpportunity opportunity,
            OpportunityDraftRequest request
    ) {

        opportunity.setTitle(
                normalizeRequired(request.title())
        );

        opportunity.setSummary(
                normalizeOptional(request.summary())
        );

        opportunity.setAbstractText(
                normalizeOptional(request.abstractText())
        );

        opportunity.setProblemStatement(
                normalizeOptional(request.problemStatement())
        );

        opportunity.setResearchArea(
                normalizeOptional(request.researchArea())
        );

        opportunity.setProjectStage(
                request.projectStage()
        );

        opportunity.setExpectedTasks(
                normalizeOptional(request.expectedTasks())
        );

        opportunity.setExpectedDeliverables(
                normalizeOptional(request.expectedDeliverables())
        );

        opportunity.setExpectedCommitmentHoursPerWeek(
                request.expectedCommitmentHoursPerWeek()
        );

        opportunity.setDurationWeeks(
                request.durationWeeks()
        );

        opportunity.setExpectedStartDate(
                request.expectedStartDate()
        );

        opportunity.setApplicationDeadlineAt(
                request.applicationDeadlineAt()
        );

        opportunity.setCreditExpectations(
                normalizeOptional(request.creditExpectations())
        );

        opportunity.setDataAccessRestrictions(
                normalizeOptional(request.dataAccessRestrictions())
        );

        opportunity.setConfidentialityLevel(
                request.confidentialityLevel() == null
                        ? OpportunityConfidentialityLevel.STANDARD
                        : request.confidentialityLevel()
        );

        opportunity.setVisibility(
                request.visibility() == null
                        ? OpportunityVisibility.CAMPUS
                        : request.visibility()
        );

        // Lifecycle state is never accepted from the client.

        opportunity.setStatus(OpportunityStatus.DRAFT);
        opportunity.setPublishedAt(null);
    }


    // =====================================================
    // FULL REPLACE CHILDREN
    // =====================================================

    private void replaceChildren(
            ResearchOpportunity opportunity,
            OpportunityDraftRequest request,
            boolean flushExistingChildren
    ) {

        if (flushExistingChildren) {

            opportunity.getFocusAreas().clear();
            opportunity.getRoles().clear();

            entityManager.flush();
        }

        List<OpportunityRoleRequest> roleRequests =
                request.roles() == null
                        ? List.of()
                        : request.roles();

        List<OpportunityRequirementRequest> generalRequirements =
                request.requirements() == null
                        ? List.of()
                        : request.requirements();

        for (int index = 0; index < roleRequests.size(); index++) {

            OpportunityRoleRequest roleRequest =
                    roleRequests.get(index);

            OpportunityRole role =
                    createRole(roleRequest, index);

            opportunity.addRole(role);

            List<OpportunityRequirementRequest> roleRequirements =
                    roleRequest.requirements() == null
                            ? List.of()
                            : roleRequest.requirements();

            for (int requirementIndex = 0;
                 requirementIndex < roleRequirements.size();
                 requirementIndex++) {

                OpportunityFocusArea focusArea =
                        createFocusArea(
                                roleRequirements.get(requirementIndex),
                                requirementIndex
                        );

                focusArea.setOpportunityRole(role);

                opportunity.addFocusArea(focusArea);
            }
        }

        for (int index = 0;
             index < generalRequirements.size();
             index++) {

            opportunity.addFocusArea(
                    createFocusArea(
                            generalRequirements.get(index),
                            index
                    )
            );
        }
    }


    private OpportunityRole createRole(
            OpportunityRoleRequest request,
            int defaultOrder
    ) {

        OpportunityRole role =
                new OpportunityRole();

        role.setRoleName(
                normalizeRequired(request.roleName())
        );

        role.setDescription(
                normalizeOptional(request.description())
        );

        role.setResponsibilities(
                normalizeOptional(request.responsibilities())
        );

        role.setOpeningsTotal(
                request.openingsTotal()
        );

        role.setDisplayOrder(
                request.displayOrder() == null
                        ? defaultOrder
                        : request.displayOrder()
        );

        return role;
    }


    private OpportunityFocusArea createFocusArea(
            OpportunityRequirementRequest request,
            int defaultOrder
    ) {

        OpportunityFocusArea focusArea =
                new OpportunityFocusArea();

        focusArea.setRequirementType(
                request.requirementType()
        );

        focusArea.setName(
                normalizeRequired(request.name())
        );

        focusArea.setDisplayOrder(
                request.displayOrder() == null
                        ? defaultOrder
                        : request.displayOrder()
        );

        return focusArea;
    }


    // =====================================================
    // VALIDATE FULL DRAFT COLLECTIONS
    // =====================================================

    private void validateDraftCollections(
            OpportunityDraftRequest request
    ) {

        Set<String> roleNames = new HashSet<>();

        Set<String> requirementKeys = new HashSet<>();

        List<OpportunityRoleRequest> roles =
                request.roles() == null
                        ? List.of()
                        : request.roles();

        List<OpportunityRequirementRequest> generalRequirements =
                request.requirements() == null
                        ? List.of()
                        : request.requirements();

        for (OpportunityRoleRequest role : roles) {

            String normalizedRoleName =
                    normalizeRequired(role.roleName())
                            .toLowerCase(Locale.ROOT);

            if (!roleNames.add(normalizedRoleName)) {

                throw badRequest(
                        "Duplicate recruitment role names are not allowed."
                );
            }

            List<OpportunityRequirementRequest> roleRequirements =
                    role.requirements() == null
                            ? List.of()
                            : role.requirements();

            validateRequirementNames(
                    roleRequirements,
                    "ROLE:" + normalizedRoleName,
                    requirementKeys
            );
        }

        validateRequirementNames(
                generalRequirements,
                "GENERAL",
                requirementKeys
        );
    }


    private void validateRequirementNames(
            List<OpportunityRequirementRequest> requirements,
            String scope,
            Set<String> existingKeys
    ) {

        for (OpportunityRequirementRequest requirement : requirements) {

            String normalizedName =
                    normalizeRequired(requirement.name())
                            .toLowerCase(Locale.ROOT);

            String key =
                    scope
                            + ":"
                            + requirement.requirementType().name()
                            + ":"
                            + normalizedName;

            if (!existingKeys.add(key)) {

                throw badRequest(
                        "Duplicate research requirements are not allowed in the same scope."
                );
            }
        }
    }


    // =====================================================
    // PATCH FIELD VALIDATION
    // =====================================================

    private void rejectUnknownPatchFields(
            Map<String, Object> changes
    ) {

        for (String field : changes.keySet()) {

            if (!PATCHABLE_FIELDS.contains(field)) {

                throw badRequest(
                        "This field cannot be updated through PATCH: " + field
                );
            }
        }
    }


    private String readPatchText(
            Object value,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof String text)) {

            throw badRequest(
                    field + " must be a string or null."
            );
        }

        return normalizeOptional(text);
    }


    private String readRequiredPatchText(
            Object value,
            String field
    ) {

        String text =
                readPatchText(value, field);

        if (text == null) {
            throw badRequest(
                    field + " cannot be empty or null."
            );
        }

        return text;
    }


    private void validateMaximumLength(
            String value,
            int maximum,
            String field
    ) {

        if (value != null && value.length() > maximum) {

            throw badRequest(
                    field + " cannot exceed " + maximum + " characters."
            );
        }
    }


    private <E extends Enum<E>> E readPatchEnum(
            Object value,
            Class<E> enumType,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof String name)) {

            throw badRequest(
                    field + " must be a valid enum value or null."
            );
        }

        try {

            return Enum.valueOf(enumType, name);

        } catch (IllegalArgumentException exception) {

            throw badRequest(
                    "Invalid value for " + field + ": " + name
            );
        }
    }


    private Integer readPatchInteger(
            Object value,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof Number number)) {

            throw badRequest(
                    field + " must be a number or null."
            );
        }

        try {

            return new BigDecimal(number.toString())
                    .intValueExact();

        } catch (NumberFormatException | ArithmeticException exception) {

            throw badRequest(
                    field + " must be a whole number."
            );
        }
    }


    private BigDecimal readPatchDecimal(
            Object value,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof Number number)) {

            throw badRequest(
                    field + " must be a number or null."
            );
        }

        try {

            BigDecimal decimal =
                    new BigDecimal(number.toString());

            if (decimal.compareTo(new BigDecimal("0.5")) < 0
                    || decimal.compareTo(new BigDecimal("168")) > 0) {

                throw badRequest(
                        field + " must be between 0.5 and 168."
                );
            }

            if (decimal.stripTrailingZeros().scale() > 2) {

                throw badRequest(
                        field + " cannot have more than 2 decimal places."
                );
            }

            return decimal;

        } catch (NumberFormatException exception) {

            throw badRequest(
                    field + " is invalid."
            );
        }
    }


    private LocalDate readPatchDate(
            Object value,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof String date)) {

            throw badRequest(
                    field + " must be an ISO date or null."
            );
        }

        try {

            return LocalDate.parse(date);

        } catch (DateTimeParseException exception) {

            throw badRequest(
                    field + " must use YYYY-MM-DD format."
            );
        }
    }


    private Instant readPatchInstant(
            Object value,
            String field
    ) {

        if (value == null) {
            return null;
        }

        if (!(value instanceof String timestamp)) {

            throw badRequest(
                    field + " must be an ISO-8601 timestamp or null."
            );
        }

        try {

            return Instant.parse(timestamp);

        } catch (DateTimeParseException exception) {

            throw badRequest(
                    field + " must be a valid ISO-8601 timestamp."
            );
        }
    }


    private <T> void validatePatchBean(T bean) {

        Set<ConstraintViolation<T>> violations =
                validator.validate(bean);

        if (!violations.isEmpty()) {

            String details =
                    violations.stream()
                            .map(violation ->
                                    violation.getPropertyPath()
                                            + " "
                                            + violation.getMessage()
                            )
                            .sorted()
                            .collect(Collectors.joining("; "));

            throw badRequest(details);
        }
    }


    private ResponseStatusException badRequest(String message) {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }


    // =====================================================
    // APPLY PATCH SCALAR FIELDS
    // =====================================================

    private void applyPatchScalarFields(
            ResearchOpportunity opportunity,
            Map<String, Object> changes
    ) {

        if (changes.containsKey("title")) {

            String title =
                    readRequiredPatchText(
                            changes.get("title"),
                            "title"
                    );

            if (title.length() < 5 || title.length() > 180) {

                throw badRequest(
                        "title must contain 5 to 180 characters."
                );
            }

            opportunity.setTitle(title);
        }


        if (changes.containsKey("summary")) {

            String summary =
                    readPatchText(
                            changes.get("summary"),
                            "summary"
                    );

            validateMaximumLength(
                    summary,
                    600,
                    "summary"
            );

            opportunity.setSummary(summary);
        }


        if (changes.containsKey("abstractText")) {

            opportunity.setAbstractText(
                    readPatchText(
                            changes.get("abstractText"),
                            "abstractText"
                    )
            );
        }


        if (changes.containsKey("problemStatement")) {

            opportunity.setProblemStatement(
                    readPatchText(
                            changes.get("problemStatement"),
                            "problemStatement"
                    )
            );
        }


        if (changes.containsKey("researchArea")) {

            String researchArea =
                    readPatchText(
                            changes.get("researchArea"),
                            "researchArea"
                    );

            validateMaximumLength(
                    researchArea,
                    150,
                    "researchArea"
            );

            if (researchArea != null && researchArea.length() < 2) {

                throw badRequest(
                        "researchArea must contain at least 2 characters."
                );
            }

            opportunity.setResearchArea(researchArea);
        }


        if (changes.containsKey("projectStage")) {

            opportunity.setProjectStage(
                    readPatchEnum(
                            changes.get("projectStage"),
                            OpportunityProjectStage.class,
                            "projectStage"
                    )
            );
        }


        if (changes.containsKey("expectedTasks")) {

            opportunity.setExpectedTasks(
                    readPatchText(
                            changes.get("expectedTasks"),
                            "expectedTasks"
                    )
            );
        }


        if (changes.containsKey("expectedDeliverables")) {

            opportunity.setExpectedDeliverables(
                    readPatchText(
                            changes.get("expectedDeliverables"),
                            "expectedDeliverables"
                    )
            );
        }


        if (changes.containsKey("expectedCommitmentHoursPerWeek")) {

            opportunity.setExpectedCommitmentHoursPerWeek(
                    readPatchDecimal(
                            changes.get("expectedCommitmentHoursPerWeek"),
                            "expectedCommitmentHoursPerWeek"
                    )
            );
        }


        if (changes.containsKey("durationWeeks")) {

            Integer duration =
                    readPatchInteger(
                            changes.get("durationWeeks"),
                            "durationWeeks"
                    );

            if (duration != null
                    && (duration < 1 || duration > 520)) {

                throw badRequest(
                        "durationWeeks must be between 1 and 520."
                );
            }

            opportunity.setDurationWeeks(duration);
        }


        if (changes.containsKey("expectedStartDate")) {

            opportunity.setExpectedStartDate(
                    readPatchDate(
                            changes.get("expectedStartDate"),
                            "expectedStartDate"
                    )
            );
        }


        if (changes.containsKey("applicationDeadlineAt")) {

            opportunity.setApplicationDeadlineAt(
                    readPatchInstant(
                            changes.get("applicationDeadlineAt"),
                            "applicationDeadlineAt"
                    )
            );
        }


        if (changes.containsKey("creditExpectations")) {

            opportunity.setCreditExpectations(
                    readPatchText(
                            changes.get("creditExpectations"),
                            "creditExpectations"
                    )
            );
        }


        if (changes.containsKey("dataAccessRestrictions")) {

            opportunity.setDataAccessRestrictions(
                    readPatchText(
                            changes.get("dataAccessRestrictions"),
                            "dataAccessRestrictions"
                    )
            );
        }


        if (changes.containsKey("confidentialityLevel")) {

            OpportunityConfidentialityLevel level =
                    readPatchEnum(
                            changes.get("confidentialityLevel"),
                            OpportunityConfidentialityLevel.class,
                            "confidentialityLevel"
                    );

            if (level == null) {

                throw badRequest(
                        "confidentialityLevel cannot be null."
                );
            }

            opportunity.setConfidentialityLevel(level);
        }


        if (changes.containsKey("visibility")) {

            OpportunityVisibility visibility =
                    readPatchEnum(
                            changes.get("visibility"),
                            OpportunityVisibility.class,
                            "visibility"
                    );

            if (visibility == null) {

                throw badRequest(
                        "visibility cannot be null."
                );
            }

            opportunity.setVisibility(visibility);
        }
    }


    // =====================================================
    // PARSE PATCH COLLECTIONS
    // =====================================================

    private void rejectUnknownNestedFields(
            Map<?, ?> values,
            Set<String> allowedFields,
            String context
    ) {

        for (Object key : values.keySet()) {

            if (!(key instanceof String field)
                    || !allowedFields.contains(field)) {

                throw badRequest(
                        "Unsupported field inside " + context + ": " + key
                );
            }
        }
    }


    private String readNestedText(
            Map<?, ?> values,
            String field
    ) {

        return readPatchText(
                values.get(field),
                field
        );
    }


    private Integer readNestedInteger(
            Map<?, ?> values,
            String field
    ) {

        return readPatchInteger(
                values.get(field),
                field
        );
    }


    private <E extends Enum<E>> E readNestedEnum(
            Map<?, ?> values,
            String field,
            Class<E> enumType
    ) {

        return readPatchEnum(
                values.get(field),
                enumType,
                field
        );
    }


    private List<OpportunityRoleRequest> parsePatchRoles(
            Object raw
    ) {

        if (!(raw instanceof List<?> items)) {

            throw badRequest(
                    "roles must be an array. Use [] to clear all roles."
            );
        }

        if (items.size() > 30) {

            throw badRequest(
                    "An opportunity cannot contain more than 30 roles."
            );
        }

        List<OpportunityRoleRequest> result =
                new ArrayList<>();

        for (Object item : items) {

            if (!(item instanceof Map<?, ?> values)) {

                throw badRequest(
                        "Each role must be a JSON object."
                );
            }

            rejectUnknownNestedFields(
                    values,
                    ROLE_PATCH_FIELDS,
                    "role"
            );

            List<OpportunityRequirementRequest> requirements = null;

            if (values.containsKey("requirements")) {

                if (values.get("requirements") == null) {

                    throw badRequest(
                            "Role requirements must be an array or omitted. Use [] to clear them."
                    );
                }

                requirements =
                        parsePatchRequirements(
                                values.get("requirements"),
                                "role requirements",
                                20
                        );
            }

            OpportunityRoleRequest request =
                    new OpportunityRoleRequest(
                            readNestedText(values, "roleName"),
                            readNestedText(values, "description"),
                            readNestedText(values, "responsibilities"),
                            readNestedInteger(values, "openingsTotal"),
                            readNestedInteger(values, "displayOrder"),
                            requirements
                    );

            validatePatchBean(request);

            result.add(request);
        }

        return result;
    }


    private List<OpportunityRequirementRequest> parsePatchRequirements(
            Object raw,
            String field,
            int maximum
    ) {

        if (!(raw instanceof List<?> items)) {

            throw badRequest(
                    field + " must be an array. Use [] to clear it."
            );
        }

        if (items.size() > maximum) {

            throw badRequest(
                    field + " cannot contain more than " + maximum + " items."
            );
        }

        List<OpportunityRequirementRequest> result =
                new ArrayList<>();

        for (Object item : items) {

            if (!(item instanceof Map<?, ?> values)) {

                throw badRequest(
                        "Each requirement must be a JSON object."
                );
            }

            rejectUnknownNestedFields(
                    values,
                    REQUIREMENT_PATCH_FIELDS,
                    "requirement"
            );

            OpportunityRequirementRequest request =
                    new OpportunityRequirementRequest(
                            readNestedEnum(
                                    values,
                                    "requirementType",
                                    OpportunityRequirementType.class
                            ),
                            readNestedText(values, "name"),
                            readNestedInteger(values, "displayOrder")
                    );

            validatePatchBean(request);

            result.add(request);
        }

        return result;
    }


    // =====================================================
    // VALIDATE PATCH COLLECTIONS
    // =====================================================

    private void validatePatchCollections(
            List<OpportunityRoleRequest> roles,
            List<OpportunityRequirementRequest> generalRequirements
    ) {

        Set<String> roleNames = new HashSet<>();

        Set<String> requirementKeys = new HashSet<>();

        if (roles != null) {

            for (OpportunityRoleRequest role : roles) {

                validatePatchBean(role);

                String normalizedRoleName =
                        normalizeRequired(role.roleName())
                                .toLowerCase(Locale.ROOT);

                if (!roleNames.add(normalizedRoleName)) {

                    throw badRequest(
                            "Duplicate recruitment role names are not allowed."
                    );
                }

                List<OpportunityRequirementRequest> roleRequirements =
                        role.requirements() == null
                                ? List.of()
                                : role.requirements();

                addPatchRequirementKeys(
                        roleRequirements,
                        "ROLE:" + normalizedRoleName,
                        requirementKeys
                );
            }
        }

        if (generalRequirements != null) {

            addPatchRequirementKeys(
                    generalRequirements,
                    "GENERAL",
                    requirementKeys
            );
        }
    }


    private void addPatchRequirementKeys(
            List<OpportunityRequirementRequest> requirements,
            String scope,
            Set<String> existingKeys
    ) {

        for (OpportunityRequirementRequest requirement : requirements) {

            validatePatchBean(requirement);

            String normalizedName =
                    normalizeRequired(requirement.name())
                            .toLowerCase(Locale.ROOT);

            String key =
                    scope
                            + ":"
                            + requirement.requirementType().name()
                            + ":"
                            + normalizedName;

            if (!existingKeys.add(key)) {

                throw badRequest(
                        "Duplicate requirements are not allowed in the same scope."
                );
            }
        }
    }


    // =====================================================
    // PATCH COLLECTIONS INDEPENDENTLY
    // =====================================================

    private void applyPatchCollections(
            ResearchOpportunity opportunity,
            boolean rolesPresent,
            List<OpportunityRoleRequest> roleRequests,
            boolean requirementsPresent,
            List<OpportunityRequirementRequest> generalRequirements
    ) {

        if (!rolesPresent && !requirementsPresent) {
            return;
        }

        // Replacing roles also replaces their old role-specific requirements.
        // General requirements remain untouched.

        if (rolesPresent) {

            opportunity.getFocusAreas().removeIf(
                    focusArea ->
                            focusArea.getOpportunityRole() != null
            );

            opportunity.getRoles().clear();
        }

        // Replacing general requirements does not affect role requirements.

        if (requirementsPresent) {

            opportunity.getFocusAreas().removeIf(
                    focusArea ->
                            focusArea.getOpportunityRole() == null
            );
        }

        // Flush orphan deletions before inserting new rows.

        entityManager.flush();

        // Insert replacement roles and their requirements.

        if (rolesPresent) {

            for (int index = 0;
                 index < roleRequests.size();
                 index++) {

                OpportunityRoleRequest request =
                        roleRequests.get(index);

                OpportunityRole role =
                        createRole(request, index);

                opportunity.addRole(role);

                List<OpportunityRequirementRequest> roleRequirements =
                        request.requirements() == null
                                ? List.of()
                                : request.requirements();

                for (int requirementIndex = 0;
                     requirementIndex < roleRequirements.size();
                     requirementIndex++) {

                    OpportunityFocusArea focusArea =
                            createFocusArea(
                                    roleRequirements.get(requirementIndex),
                                    requirementIndex
                            );

                    focusArea.setOpportunityRole(role);

                    opportunity.addFocusArea(focusArea);
                }
            }
        }

        // Insert replacement general requirements.

        if (requirementsPresent) {

            for (int index = 0;
                 index < generalRequirements.size();
                 index++) {

                opportunity.addFocusArea(
                        createFocusArea(
                                generalRequirements.get(index),
                                index
                        )
                );
            }
        }
    }


    // =====================================================
    // RESPONSE MAPPING
    // =====================================================

    private OpportunityDraftResponse toResponse(
            ResearchOpportunity opportunity
    ) {

        List<OpportunityDraftResponse.RequirementItem> generalRequirements =
                opportunity.getFocusAreas()
                        .stream()
                        .filter(focusArea ->
                                focusArea.getOpportunityRole() == null
                        )
                        .map(this::toRequirementItem)
                        .toList();

        List<OpportunityDraftResponse.RoleItem> roleItems =
                opportunity.getRoles()
                        .stream()
                        .map(role -> {

                            List<OpportunityDraftResponse.RequirementItem>
                                    roleRequirements =
                                    opportunity.getFocusAreas()
                                            .stream()
                                            .filter(focusArea ->
                                                    focusArea.getOpportunityRole() != null
                                                            && focusArea.getOpportunityRole()
                                                            .getId()
                                                            .equals(role.getId())
                                            )
                                            .map(this::toRequirementItem)
                                            .toList();

                            return new OpportunityDraftResponse.RoleItem(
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

        return new OpportunityDraftResponse(

                opportunity.getId(),

                opportunity.getCreatorAffiliation().getId(),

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

                opportunity.getVisibility(),

                opportunity.getStatus(),

                opportunity.getPublishedAt(),

                generalRequirements,

                roleItems,

                opportunity.getVersion(),

                opportunity.getCreatedAt(),

                opportunity.getUpdatedAt()
        );
    }


    private OpportunityDraftResponse.RequirementItem toRequirementItem(
            OpportunityFocusArea focusArea
    ) {

        UUID roleId =
                focusArea.getOpportunityRole() == null
                        ? null
                        : focusArea.getOpportunityRole().getId();

        return new OpportunityDraftResponse.RequirementItem(
                focusArea.getId(),
                roleId,
                focusArea.getRequirementType(),
                focusArea.getName(),
                focusArea.getDisplayOrder()
        );
    }


    // =====================================================
    // NORMALIZATION AND ERROR HELPERS
    // =====================================================

    private String normalizeRequired(String value) {

        if (value == null || value.isBlank()) {

            throw badRequest(
                    "A required text field is missing."
            );
        }

        return value.trim();
    }


    private String normalizeOptional(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }


    private ResponseStatusException draftNotFound() {

        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Opportunity draft not found."
        );
    }


    private record CreatorContext(
            User user,
            Affiliation affiliation
    ) {
    }
}