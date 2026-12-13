package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityApplicationPageResponse;
import com.researchconnect.dto.OpportunityApplicationRequest;
import com.researchconnect.dto.OpportunityApplicationResponse;
import com.researchconnect.dto.OpportunityApplicationStatusRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.OpportunityInvitationRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectInvitationRepository;
import com.researchconnect.repository.ResearchProjectRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.OpportunityApplicationService;
import com.researchconnect.service.CollaborationEmailNotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OpportunityApplicationServiceImpl
        implements OpportunityApplicationService {

    private static final String DIU_INSTITUTION_CODE = "DIU";
    private static final int MAX_PAGE_SIZE = 50;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private ResearchOpportunityRepository researchOpportunityRepository;

    @Autowired
    private ResearchProjectRepository researchProjectRepository;

    @Autowired
    private ResearchProjectMemberRepository researchProjectMemberRepository;

    @Autowired
    private ResearchProjectInvitationRepository researchProjectInvitationRepository;

    @Autowired
    private OpportunityRoleRepository opportunityRoleRepository;

    @Autowired
    private OpportunityApplicationRepository opportunityApplicationRepository;

    @Autowired
    private OpportunityInvitationRepository opportunityInvitationRepository;

    @Autowired
    private CollaborationEmailNotificationService collaborationEmailNotificationService;

    @Autowired
    private CollaborationRequestAuditTrailService collaborationRequestAuditTrailService;

    @Autowired
    private ResearcherProfileRepository researcherProfileRepository;


    // =====================================================
    // SUBMIT APPLICATION
    // =====================================================

    @Override
    @Transactional
    public OpportunityApplicationResponse applyToOpportunity(
            UUID authenticatedApplicantId,
            UUID opportunityId,
            OpportunityApplicationRequest request
    ) {

        ResearchOpportunity preliminaryOpportunity =
                researchOpportunityRepository.findById(opportunityId)
                        .orElseThrow(this::opportunityNotFound);

        UUID creatorId = preliminaryOpportunity.getCreator().getId();

        if (creatorId.equals(authenticatedApplicantId)) {
            throw conflict(
                    "An opportunity creator cannot apply to their own opportunity."
            );
        }

        // Lock both accounts in a stable order before locking either
        // affiliation or the opportunity row. This also prevents an
        // application from racing account deactivation of either party.
        lockActiveUsersInOrder(authenticatedApplicantId, creatorId);
        validateResearcherRole(authenticatedApplicantId);
        validateResearcherRole(creatorId);

        ApplicantContext applicantContext =
                new ApplicantContext(
                        userRepository.findById(authenticatedApplicantId)
                                .orElseThrow(ProfileFlowException::userNotFound),
                        requireEligibleAffiliationForUpdate(
                                authenticatedApplicantId,
                                request.affiliationId()
                        )
                );

        Affiliation creatorAffiliation =
                requireEligibleAffiliationForUpdate(
                        creatorId,
                        preliminaryOpportunity.getCreatorAffiliation().getId()
                );

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findByIdForUpdate(opportunityId)
                        .orElseThrow(this::opportunityNotFound);

        if (!opportunity.getCreator().getId().equals(creatorId)
                || !opportunity.getCreatorAffiliation().getId().equals(
                creatorAffiliation.getId()
        )) {
            throw conflict(
                    "The opportunity ownership or institutional affiliation changed."
            );
        }

        validateOpportunityAcceptingApplications(opportunity);

        OpportunityRole role =
                opportunityRoleRepository
                        .findOwnedByIdForUpdate(
                                request.opportunityRoleId(),
                                opportunityId
                        )
                        .orElseThrow(() -> conflict(
                                "The selected role does not belong to this opportunity."
                        ));

        ensureRoleHasCapacity(role);

        if (opportunityApplicationRepository.existsByOpportunity_IdAndApplicant_IdAndStatusIn(
                opportunityId,
                authenticatedApplicantId,
                List.of(
                        OpportunityApplicationStatus.SUBMITTED,
                        OpportunityApplicationStatus.UNDER_REVIEW,
                        OpportunityApplicationStatus.ACCEPTED,
                        OpportunityApplicationStatus.REJECTED,
                        OpportunityApplicationStatus.WITHDRAWN
                )
        )) {

            throw conflict(
                    "You have already submitted an application for this opportunity."
            );
        }

        if (opportunityInvitationRepository
                .existsByOpportunity_IdAndInvitee_IdAndStatusIn(
                        opportunityId,
                        authenticatedApplicantId,
                        List.of(
                                OpportunityInvitationStatus.PENDING,
                                OpportunityInvitationStatus.ACCEPTED
                        )
                )) {
            throw conflict(
                    "You already have an active invitation for this opportunity. Review or respond to that invitation instead of applying."
            );
        }

        String statement = request.applicationStatement().trim();
        if (statement.length() < 30 || statement.length() > 3000) {
            throw badRequest(
                    "Application statement must contain 30 to 3000 non-padding characters."
            );
        }

        OpportunityApplication application =
                new OpportunityApplication();

        application.setOpportunity(opportunity);
        application.setOpportunityRole(role);
        application.setApplicant(applicantContext.user());
        application.setApplicantAffiliation(
                applicantContext.affiliation()
        );
        application.setApplicationStatement(statement);
        application.setStatus(OpportunityApplicationStatus.SUBMITTED);
        application.setSubmittedAt(Instant.now());

        OpportunityApplication saved =
                opportunityApplicationRepository.saveAndFlush(
                        application
                );

        collaborationRequestAuditTrailService.recordApplicationTransition(
                saved, applicantContext.user(), null, saved.getStatus(), null
        );
        collaborationEmailNotificationService.queueApplicationSubmitted(saved);

        return toResponse(saved, loadProfile(saved.getApplicant().getId()));
    }


    // =====================================================
    // APPLICANT: LIST OWN APPLICATIONS
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityApplicationPageResponse getMyApplications(
            UUID authenticatedApplicantId,
            OpportunityApplicationStatus status,
            int page,
            int size
    ) {

        requireEligibleResearcherForRead(authenticatedApplicantId);
        Pageable pageable = createPageable(page, size);

        Page<OpportunityApplication> applicationPage =
                opportunityApplicationRepository
                        .findApplicantApplications(
                                authenticatedApplicantId,
                                status,
                                pageable
                        );

        return toPageResponse(applicationPage);
    }


    // =====================================================
    // CREATOR: LIST APPLICATIONS ACROSS OWN OPPORTUNITIES
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityApplicationPageResponse getReceivedApplications(
            UUID authenticatedCreatorId,
            OpportunityApplicationStatus status,
            int page,
            int size
    ) {

        requireEligibleResearcherForRead(authenticatedCreatorId);

        List<AffiliationType> eligibleAffiliationTypes =
                new java.util.ArrayList<>();

        if (userRoleRepository.existsByUser_IdAndRole_Code(
                authenticatedCreatorId, "STUDENT")) {
            eligibleAffiliationTypes.add(AffiliationType.STUDENT);
        }

        if (userRoleRepository.existsByUser_IdAndRole_Code(
                authenticatedCreatorId, "FACULTY")) {
            eligibleAffiliationTypes.add(AffiliationType.FACULTY);
        }

        Pageable pageable = createPageable(page, size);

        Page<OpportunityApplication> applicationPage =
                opportunityApplicationRepository.findReceivedApplications(
                        authenticatedCreatorId,
                        DIU_INSTITUTION_CODE,
                        AffiliationVerificationStatus.VERIFIED,
                        eligibleAffiliationTypes,
                        status,
                        pageable
                );

        return toPageResponse(applicationPage);
    }


    // =====================================================
    // APPLICANT: GET ONE APPLICATION
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityApplicationResponse getMyApplication(
            UUID authenticatedApplicantId,
            UUID applicationId
    ) {

        requireEligibleResearcherForRead(authenticatedApplicantId);

        OpportunityApplication application =
                opportunityApplicationRepository
                        .findByIdAndApplicant_Id(
                                applicationId,
                                authenticatedApplicantId
                        )
                        .orElseThrow(this::applicationNotFound);

        return toResponse(
                application,
                loadProfile(application.getApplicant().getId())
        );
    }


    // =====================================================
    // APPLICANT: WITHDRAW APPLICATION
    // =====================================================

    @Override
    @Transactional
    public OpportunityApplicationResponse withdrawApplication(
            UUID authenticatedApplicantId,
            UUID applicationId
    ) {

        OpportunityApplication preliminary =
                opportunityApplicationRepository
                        .findByIdAndApplicant_Id(
                                applicationId,
                                authenticatedApplicantId
                        )
                        .orElseThrow(this::applicationNotFound);

        requireActiveUserForUpdate(authenticatedApplicantId);
        validateResearcherRole(authenticatedApplicantId);

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findByIdForUpdate(
                                preliminary.getOpportunity().getId()
                        )
                        .orElseThrow(this::opportunityNotFound);

        opportunityRoleRepository
                .findOwnedByIdForUpdate(
                        preliminary.getOpportunityRole().getId(),
                        opportunity.getId()
                )
                .orElseThrow(this::applicationNotFound);

        OpportunityApplication application =
                opportunityApplicationRepository
                        .findByIdAndApplicantIdForUpdate(
                                applicationId,
                                authenticatedApplicantId
                        )
                        .orElseThrow(this::applicationNotFound);

        if (application.getStatus() != OpportunityApplicationStatus.SUBMITTED
                && application.getStatus()
                != OpportunityApplicationStatus.UNDER_REVIEW) {

            throw conflict(
                    "Only submitted or under-review applications can be withdrawn."
            );
        }

        OpportunityApplicationStatus previousStatus = application.getStatus();
        application.setStatus(OpportunityApplicationStatus.WITHDRAWN);

        OpportunityApplication saved =
                opportunityApplicationRepository.saveAndFlush(
                        application
                );

        collaborationRequestAuditTrailService.recordApplicationTransition(
                saved, application.getApplicant(), previousStatus, saved.getStatus(), null
        );
        collaborationEmailNotificationService.queueApplicationWithdrawn(saved);

        return toResponse(saved, loadProfile(saved.getApplicant().getId()));
    }


    // =====================================================
    // CREATOR: LIST APPLICATIONS FOR AN OPPORTUNITY
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityApplicationPageResponse getOpportunityApplications(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            OpportunityApplicationStatus status,
            int page,
            int size
    ) {

        ResearchOpportunity opportunity =
                requireEligibleOpportunityOwnerForRead(
                        authenticatedCreatorId,
                        opportunityId
                );

        Pageable pageable = createPageable(page, size);

        Page<OpportunityApplication> applicationPage =
                opportunityApplicationRepository
                        .findCreatorApplications(
                                opportunity.getId(),
                                authenticatedCreatorId,
                                status,
                                pageable
                        );

        return toPageResponse(applicationPage);
    }


    // =====================================================
    // CREATOR: GET ONE APPLICATION
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public OpportunityApplicationResponse getOpportunityApplication(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            UUID applicationId
    ) {

        requireEligibleOpportunityOwnerForRead(
                authenticatedCreatorId,
                opportunityId
        );

        OpportunityApplication application =
                opportunityApplicationRepository
                        .findByIdAndOpportunity_IdAndOpportunity_Creator_Id(
                                applicationId,
                                opportunityId,
                                authenticatedCreatorId
                        )
                        .orElseThrow(this::applicationNotFound);

        return toResponse(
                application,
                loadProfile(application.getApplicant().getId())
        );
    }


    // =====================================================
    // CREATOR: REVIEW APPLICATION
    // =====================================================

    @Override
    @Transactional
    public OpportunityApplicationResponse updateApplicationStatus(
            UUID authenticatedCreatorId,
            UUID opportunityId,
            UUID applicationId,
            OpportunityApplicationStatusRequest request
    ) {

        OpportunityApplication preliminary =
                opportunityApplicationRepository
                        .findByIdAndOpportunity_IdAndOpportunity_Creator_Id(
                                applicationId,
                                opportunityId,
                                authenticatedCreatorId
                        )
                        .orElseThrow(this::applicationNotFound);

        UUID applicantId = preliminary.getApplicant().getId();
        UUID preliminaryProjectId = preliminary.getOpportunity().getResearchProject() == null
                ? null
                : preliminary.getOpportunity().getResearchProject().getId();
        ResearchProject lockedProject = null;

        // Lock order: Users -> Project -> verified Affiliations -> Opportunity
        // -> Role -> Application. All Project-linked acceptance paths use this.
        if (request.status() == OpportunityApplicationStatus.ACCEPTED) {
            lockActiveUsersInOrder(authenticatedCreatorId, applicantId);
            validateResearcherRole(applicantId);
            if (preliminaryProjectId != null) {
                lockedProject = researchProjectRepository.findOwnedByIdForUpdate(
                        preliminaryProjectId, authenticatedCreatorId
                ).orElseThrow(this::opportunityNotFound);
                if (lockedProject.getStatus() != ResearchProjectStatus.DRAFT
                        && lockedProject.getStatus() != ResearchProjectStatus.ACTIVE) {
                    throw conflict("The linked Project is not accepting recruitment members.");
                }
            }
        }

        CreatorContext creatorContext =
                requireEligibleCreatorForUpdate(
                        authenticatedCreatorId,
                        preliminary.getOpportunity()
                                .getCreatorAffiliation().getId()
                );

        Affiliation applicantAffiliation = null;

        if (request.status() == OpportunityApplicationStatus.ACCEPTED) {

            applicantAffiliation =
                    requireEligibleAffiliationForUpdate(
                            applicantId,
                            preliminary.getApplicantAffiliation().getId()
                    );

        }

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findOwnedByIdForUpdate(
                                opportunityId,
                                authenticatedCreatorId
                        )
                        .orElseThrow(this::opportunityNotFound);

        if (!opportunity.getCreatorAffiliation().getId().equals(
                creatorContext.affiliation().getId()
        )) {

            throw new AccessDeniedException(
                    "The opportunity's original affiliation is no longer current."
            );
        }

        UUID lockedOpportunityProjectId = opportunity.getResearchProject() == null
                ? null
                : opportunity.getResearchProject().getId();
        if (!java.util.Objects.equals(preliminaryProjectId, lockedOpportunityProjectId)
                || (lockedProject != null && !lockedProject.getId().equals(lockedOpportunityProjectId))) {
            throw conflict("The Opportunity's linked Project changed while the application was being accepted. Refresh and try again.");
        }

        OpportunityRole role =
                opportunityRoleRepository
                        .findOwnedByIdForUpdate(
                                preliminary.getOpportunityRole().getId(),
                                opportunityId
                        )
                        .orElseThrow(this::applicationNotFound);

        OpportunityApplication application =
                opportunityApplicationRepository
                        .findByIdAndOpportunityIdForUpdate(
                                applicationId,
                                opportunityId
                        )
                        .orElseThrow(this::applicationNotFound);

        // Re-check the owner and child links after acquiring row locks.
        if (!application.getOpportunity().getCreator().getId().equals(
                authenticatedCreatorId
        ) || !application.getOpportunityRole().getId().equals(role.getId())) {

            throw this.applicationNotFound();
        }

        OpportunityApplicationStatus targetStatus = request.status();

        if (application.getStatus() == targetStatus) {
            return toResponse(
                    application,
                    loadProfile(application.getApplicant().getId())
            );
        }

        OpportunityApplicationStatus previousStatus = application.getStatus();
        validateReviewTransition(previousStatus, targetStatus);

        ResearchProjectMember existingProjectMember = null;
        if (targetStatus == OpportunityApplicationStatus.ACCEPTED && lockedProject != null) {
            existingProjectMember = researchProjectMemberRepository
                    .findCurrentMembershipForUpdate(lockedProject.getId(), applicantId)
                    .orElse(null);
            if (existingProjectMember != null && existingProjectMember.getOpportunityRole() != null) {
                throw conflict("This researcher already has a recruitment role in the linked Project.");
            }
        }

        if (targetStatus == OpportunityApplicationStatus.ACCEPTED) {

            if (opportunity.getStatus() != OpportunityStatus.OPEN
                    || opportunity.getModerationStatus() != OpportunityModerationStatus.VISIBLE) {
                throw conflict(
                        "Applications can only be accepted while the opportunity is OPEN and visible."
                );
            }

            if (opportunity.getResearchProject() != null) {
                ResearchProjectStatus projectStatus = opportunity.getResearchProject().getStatus();
                if (projectStatus != ResearchProjectStatus.DRAFT
                        && projectStatus != ResearchProjectStatus.ACTIVE) {
                    throw conflict(
                            "Applications cannot be accepted while the linked Project is on hold or terminal."
                    );
                }
            }

            if (applicantAffiliation == null) {
                throw new IllegalStateException(
                        "Applicant affiliation was not locked for acceptance."
                );
            }

            ensureRoleHasCapacity(role);
            role.setFilledOpenings(role.getFilledOpenings() + 1);

            List<OpportunityRole> allRoles =
                    opportunityRoleRepository
                            .findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(
                                    opportunityId
                            );

            boolean everyRoleFilled =
                    !allRoles.isEmpty()
                            && allRoles.stream().allMatch(
                            candidate -> candidate.getFilledOpenings()
                                    >= candidate.getOpeningsTotal()
                    );

            if (everyRoleFilled) {
                opportunity.setStatus(OpportunityStatus.FILLED);
            }
        }

        application.setStatus(targetStatus);
        application.setReviewedAt(Instant.now());
        application.setReviewedBy(creatorContext.user());
        application.setDecisionNote(normalizeOptional(request.decisionNote()));

        OpportunityApplication saved =
                opportunityApplicationRepository.saveAndFlush(
                        application
                );

        collaborationRequestAuditTrailService.recordApplicationTransition(
                saved, creatorContext.user(), previousStatus,
                saved.getStatus(), saved.getDecisionNote()
        );
        collaborationEmailNotificationService.queueApplicationStatusChanged(saved);

        // If the owner sent a legacy direct Project invitation after the
        // application was submitted, acceptance through the role-specific
        // recruitment path supersedes that pending inbox action. Cancel it in
        // this same Project-locked transaction so the researcher cannot accept
        // a second, role-less membership invitation after joining by application.
        if (targetStatus == OpportunityApplicationStatus.ACCEPTED && lockedProject != null) {
            List<OpportunityInvitation> pendingRoleInvitations =
                    opportunityInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                            lockedProject.getId(), applicantId);
            for (OpportunityInvitation roleInvitation : pendingRoleInvitations) {
                OpportunityInvitationStatus previousRoleInvitationStatus = roleInvitation.getStatus();
                roleInvitation.setStatus(OpportunityInvitationStatus.CANCELLED);
                roleInvitation.setRespondedAt(Instant.now());
                OpportunityInvitation cancelledRoleInvitation =
                        opportunityInvitationRepository.saveAndFlush(roleInvitation);
                collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                        cancelledRoleInvitation, creatorContext.user(), previousRoleInvitationStatus,
                        cancelledRoleInvitation.getStatus(),
                        "Cancelled because another recruitment application for this Project was accepted.");
                collaborationEmailNotificationService.queueInvitationCancelled(cancelledRoleInvitation);
            }

            List<ResearchProjectInvitation> pendingProjectInvitations =
                    researchProjectInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                            lockedProject.getId(), applicantId);
            for (ResearchProjectInvitation projectInvitation : pendingProjectInvitations) {
                ResearchProjectInvitationStatus previousInvitationStatus = projectInvitation.getStatus();
                projectInvitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
                projectInvitation.setRespondedAt(Instant.now());
                ResearchProjectInvitation cancelledProjectInvitation =
                        researchProjectInvitationRepository.saveAndFlush(projectInvitation);
                collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                        cancelledProjectInvitation, creatorContext.user(), previousInvitationStatus,
                        cancelledProjectInvitation.getStatus(),
                        "Cancelled because the linked Opportunity application was accepted.");
                collaborationEmailNotificationService.queueProjectInvitationCancelled(
                        cancelledProjectInvitation);
            }
        }

        // An accepted application for a Project-linked Opportunity also grants
        // Project membership in this transaction. DRAFT Projects grant preview
        // membership only; workspace reads still require ACTIVE membership.
        if (targetStatus == OpportunityApplicationStatus.ACCEPTED && lockedProject != null) {
            ResearchProjectMember member = existingProjectMember;
            if (member == null) {
                member = new ResearchProjectMember();
                member.setProject(lockedProject);
                member.setMember(saved.getApplicant());
                member.setMemberAffiliation(saved.getApplicantAffiliation());
                member.setStatus(lockedProject.getStatus() == ResearchProjectStatus.DRAFT
                        ? ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
                        : ResearchProjectMembershipStatus.ACTIVE);
                member.setJoinedAt(Instant.now());
            }
            member.setOpportunity(saved.getOpportunity());
            member.setOpportunityRole(saved.getOpportunityRole());
            member.setApplication(saved);
            researchProjectMemberRepository.saveAndFlush(member);
        }

        return toResponse(
                saved,
                loadProfile(saved.getApplicant().getId())
        );
    }


    // =====================================================
    // APPLICANT AND CREATOR AUTHORIZATION
    // =====================================================

    private Affiliation requireEligibleAffiliationForUpdate(
            UUID userId,
            UUID affiliationId
    ) {

        Affiliation affiliation =
                affiliationRepository
                        .findCurrentOwnedByIdForUpdate(
                                affiliationId,
                                userId
                        )
                        .orElseThrow(() -> new AccessDeniedException(
                                "A current owned DIU affiliation is required."
                        ));

        validateAffiliationTypeMatchesRole(userId, affiliation);

        boolean verified =
                affiliationRepository
                        .existsCurrentVerifiedAffiliationById(
                                affiliationId,
                                userId,
                                DIU_INSTITUTION_CODE,
                                AffiliationVerificationStatus.VERIFIED
                        );

        if (!verified) {
            throw new AccessDeniedException(
                    "A current Admin-verified DIU affiliation is required."
            );
        }

        return affiliation;
    }


    private CreatorContext requireEligibleCreatorForUpdate(
            UUID creatorId,
            UUID affiliationId
    ) {

        User creator = requireActiveUserForUpdate(creatorId);
        validateResearcherRole(creatorId);

        Affiliation affiliation =
                requireEligibleAffiliationForUpdate(
                        creatorId,
                        affiliationId
                );

        return new CreatorContext(creator, affiliation);
    }


    private ResearchOpportunity requireEligibleOpportunityOwnerForRead(
            UUID creatorId,
            UUID opportunityId
    ) {

        ResearchOpportunity opportunity =
                researchOpportunityRepository
                        .findByIdAndCreator_Id(
                                opportunityId,
                                creatorId
                        )
                        .orElseThrow(this::opportunityNotFound);

        User creator =
                userRepository.findById(creatorId)
                        .orElseThrow(ProfileFlowException::userNotFound);

        if (creator.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "Only active accounts can manage opportunity applications."
            );
        }

        validateResearcherRole(creatorId);

        Affiliation affiliation =
                affiliationRepository
                        .findById(opportunity.getCreatorAffiliation().getId())
                        .orElseThrow(this::opportunityNotFound);

        if (!affiliation.getUser().getId().equals(creatorId)
                || !affiliation.isCurrent()) {

            throw new AccessDeniedException(
                    "The opportunity's original current affiliation is required."
            );
        }

        validateAffiliationTypeMatchesRole(creatorId, affiliation);

        boolean verified =
                affiliationRepository
                        .existsCurrentVerifiedAffiliationById(
                                affiliation.getId(),
                                creatorId,
                                DIU_INSTITUTION_CODE,
                                AffiliationVerificationStatus.VERIFIED
                        );

        if (!verified) {
            throw new AccessDeniedException(
                    "The opportunity's original DIU affiliation must remain Admin-verified."
            );
        }

        return opportunity;
    }


    private void requireEligibleResearcherForRead(UUID userId) {

        User user =
                userRepository.findById(userId)
                        .orElseThrow(ProfileFlowException::userNotFound);

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "Only active accounts can access applications."
            );
        }

        validateResearcherRole(userId);
    }


    private User requireActiveUserForUpdate(UUID userId) {

        return userRepository
                .findByIdAndAccountStatusForUpdate(
                        userId,
                        AccountStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException(
                        "An active Student or Faculty account is required."
                ));
    }


    private void lockActiveUsersInOrder(UUID firstUserId, UUID secondUserId) {

        List<UUID> userIds = List.of(firstUserId, secondUserId)
                .stream()
                .distinct()
                .sorted(Comparator.comparing(UUID::toString))
                .toList();

        for (UUID userId : userIds) {
            requireActiveUserForUpdate(userId);
        }
    }


    private void validateResearcherRole(UUID userId) {

        if (userRoleRepository.existsByUser_IdAndRole_Code(
                userId,
                "ADMIN"
        )) {

            throw new AccessDeniedException(
                    "Administrator accounts cannot submit or manage researcher applications."
            );
        }

        boolean hasStudentRole =
                userRoleRepository.existsByUser_IdAndRole_Code(
                        userId,
                        "STUDENT"
                );

        boolean hasFacultyRole =
                userRoleRepository.existsByUser_IdAndRole_Code(
                        userId,
                        "FACULTY"
                );

        if (!hasStudentRole && !hasFacultyRole) {
            throw new AccessDeniedException(
                    "Only Student and Faculty accounts can use opportunity applications."
            );
        }
    }


    private void validateAffiliationTypeMatchesRole(
            UUID userId,
            Affiliation affiliation
    ) {

        if (!DIU_INSTITUTION_CODE.equals(affiliation.getInstitutionCode())) {
            throw new AccessDeniedException(
                    "Only DIU affiliations can be used for opportunity applications."
            );
        }

        boolean roleMatches =
                (affiliation.getAffiliationType() == AffiliationType.STUDENT
                        && userRoleRepository
                        .existsByUser_IdAndRole_Code(userId, "STUDENT"))
                        ||
                (affiliation.getAffiliationType() == AffiliationType.FACULTY
                        && userRoleRepository
                        .existsByUser_IdAndRole_Code(userId, "FACULTY"));

        if (!roleMatches) {
            throw new AccessDeniedException(
                    "The selected affiliation does not match the account's researcher role."
            );
        }
    }


    // =====================================================
    // OPPORTUNITY AND ROLE VALIDATION
    // =====================================================

    private void validateOpportunityAcceptingApplications(
            ResearchOpportunity opportunity
    ) {

        if (opportunity.getModerationStatus() != OpportunityModerationStatus.VISIBLE
                || opportunity.getStatus() != OpportunityStatus.OPEN
                || opportunity.getVisibility() != OpportunityVisibility.CAMPUS
                || opportunity.getConfidentialityLevel()
                != OpportunityConfidentialityLevel.STANDARD) {

            throw this.opportunityNotAcceptingApplications();
        }

        if (opportunity.getResearchProject() != null) {
            ResearchProjectStatus projectStatus = opportunity.getResearchProject().getStatus();
            if (projectStatus != ResearchProjectStatus.DRAFT
                    && projectStatus != ResearchProjectStatus.ACTIVE) {
                throw this.opportunityNotAcceptingApplications();
            }
        }

        Instant deadline = opportunity.getApplicationDeadlineAt();

        if (deadline == null || !deadline.isAfter(Instant.now())) {
            throw conflict(
                    "The application deadline has passed."
            );
        }
    }


    private void ensureRoleHasCapacity(OpportunityRole role) {

        if (role.getFilledOpenings() >= role.getOpeningsTotal()) {
            throw conflict(
                    "The selected opportunity role has no remaining openings."
            );
        }
    }


    private void validateReviewTransition(
            OpportunityApplicationStatus currentStatus,
            OpportunityApplicationStatus targetStatus
    ) {

        if (targetStatus != OpportunityApplicationStatus.UNDER_REVIEW
                && targetStatus != OpportunityApplicationStatus.ACCEPTED
                && targetStatus != OpportunityApplicationStatus.REJECTED) {

            throw badRequest(
                    "Creators may move applications only to UNDER_REVIEW, ACCEPTED or REJECTED."
            );
        }

        boolean valid =
                currentStatus == OpportunityApplicationStatus.SUBMITTED
                        || (currentStatus == OpportunityApplicationStatus.UNDER_REVIEW
                        && targetStatus != OpportunityApplicationStatus.UNDER_REVIEW);

        if (!valid) {
            throw conflict(
                    "The requested application status transition is not allowed."
            );
        }
    }


    // =====================================================
    // PAGINATION AND RESPONSE MAPPING
    // =====================================================

    private Pageable createPageable(int page, int size) {

        if (page < 0) {
            throw badRequest("Page must be zero or greater.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest(
                    "Page size must be between 1 and " + MAX_PAGE_SIZE + "."
            );
        }

        return PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("submittedAt"),
                        Sort.Order.desc("id")
                )
        );
    }


    private OpportunityApplicationPageResponse toPageResponse(
            Page<OpportunityApplication> applicationPage
    ) {

        List<OpportunityApplication> applications =
                applicationPage.getContent();

        Map<UUID, ResearcherProfile> profilesByUserId =
                loadProfiles(applications.stream()
                        .map(application -> application.getApplicant().getId())
                        .distinct()
                        .toList());

        List<OpportunityApplicationResponse> content =
                applications.stream()
                        .map(application ->
                                toResponse(
                                        application,
                                        profilesByUserId.get(
                                                application.getApplicant().getId()
                                        )
                                )
                        )
                        .toList();

        return new OpportunityApplicationPageResponse(
                content,
                applicationPage.getNumber(),
                applicationPage.getSize(),
                applicationPage.getTotalElements(),
                applicationPage.getTotalPages(),
                applicationPage.isFirst(),
                applicationPage.isLast()
        );
    }


    private OpportunityApplicationResponse toResponse(
            OpportunityApplication application,
            ResearcherProfile applicantProfile
    ) {

        User applicant = application.getApplicant();
        Affiliation affiliation = application.getApplicantAffiliation();

        String displayName = applicantProfile == null
                ? applicant.getUsername()
                : applicantProfile.getDisplayName();

        return new OpportunityApplicationResponse(
                application.getId(),
                application.getOpportunity().getId(),
                application.getOpportunity().getTitle(),
                application.getOpportunityRole().getId(),
                application.getOpportunityRole().getRoleName(),
                applicant.getUsername(),
                displayName,
                affiliation.getDepartmentName(),
                affiliation.getProgramName(),
                application.getApplicationStatement(),
                application.getStatus(),
                application.getSubmittedAt(),
                application.getUpdatedAt(),
                application.getReviewedAt(),
                application.getDecisionNote()
        );
    }


    private Map<UUID, ResearcherProfile> loadProfiles(
            List<UUID> applicantIds
    ) {

        if (applicantIds.isEmpty()) {
            return Map.of();
        }

        return researcherProfileRepository
                .findAllByUserIdIn(applicantIds)
                .stream()
                .collect(Collectors.toMap(
                        ResearcherProfile::getUserId,
                        profile -> profile,
                        (first, ignored) -> first,
                        HashMap::new
                ));
    }


    private ResearcherProfile loadProfile(UUID applicantId) {

        return researcherProfileRepository
                .findAllByUserIdIn(List.of(applicantId))
                .stream()
                .findFirst()
                .orElse(null);
    }


    // =====================================================
    // ERROR HELPERS
    // =====================================================

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException opportunityNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Opportunity not found."
        );
    }

    private ResponseStatusException applicationNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Opportunity application not found."
        );
    }

    private ResponseStatusException opportunityNotAcceptingApplications() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This opportunity is not accepting applications."
        );
    }

    private String normalizeOptional(String value) {

        if (value == null) {
            return null;
        }

        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private record ApplicantContext(
            User user,
            Affiliation affiliation
    ) {
    }

    private record CreatorContext(
            User user,
            Affiliation affiliation
    ) {
    }
}
