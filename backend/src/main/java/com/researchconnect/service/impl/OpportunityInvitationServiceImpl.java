package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.dto.OpportunityInvitationCreateRequest;
import com.researchconnect.dto.OpportunityInvitationDecisionRequest;
import com.researchconnect.dto.OpportunityInvitationPageResponse;
import com.researchconnect.dto.OpportunityInvitationResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityFocusArea;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.OpportunityFocusAreaRepository;
import com.researchconnect.repository.OpportunityInvitationRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectRepository;
import com.researchconnect.repository.ResearchProjectInvitationRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.CollaborationEmailNotificationService;
import com.researchconnect.service.OpportunityInvitationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OpportunityInvitationServiceImpl
        implements OpportunityInvitationService {

    private static final String DIU_INSTITUTION_CODE = "DIU";
    private static final int MAX_PAGE_SIZE = 50;

    private static final List<OpportunityInvitationStatus> ACTIVE_INVITATION_STATUSES =
            List.of(OpportunityInvitationStatus.PENDING, OpportunityInvitationStatus.ACCEPTED);

    private static final List<OpportunityApplicationStatus> ACTIVE_APPLICATION_STATUSES =
            List.of(
                    OpportunityApplicationStatus.SUBMITTED,
                    OpportunityApplicationStatus.UNDER_REVIEW,
                    OpportunityApplicationStatus.ACCEPTED
            );

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final AffiliationRepository affiliationRepository;
    private final ResearchOpportunityRepository opportunityRepository;
    private final OpportunityRoleRepository roleRepository;
    private final OpportunityFocusAreaRepository focusAreaRepository;
    private final OpportunityApplicationRepository applicationRepository;
    private final OpportunityInvitationRepository invitationRepository;
    private final ResearchProjectRepository projectRepository;
    private final ResearchProjectInvitationRepository projectInvitationRepository;
    private final ResearchProjectMemberRepository projectMemberRepository;
    private final ResearcherProfileRepository profileRepository;
    private final CollaborationEmailNotificationService emailNotificationService;
    private final CollaborationRequestAuditTrailService collaborationRequestAuditTrailService;
    private final Clock clock;

    @PersistenceContext
    private EntityManager entityManager;

    public OpportunityInvitationServiceImpl(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            AffiliationRepository affiliationRepository,
            ResearchOpportunityRepository opportunityRepository,
            OpportunityRoleRepository roleRepository,
            OpportunityFocusAreaRepository focusAreaRepository,
            OpportunityApplicationRepository applicationRepository,
            OpportunityInvitationRepository invitationRepository,
            ResearchProjectRepository projectRepository,
            ResearchProjectInvitationRepository projectInvitationRepository,
            ResearchProjectMemberRepository projectMemberRepository,
            ResearcherProfileRepository profileRepository,
            CollaborationEmailNotificationService emailNotificationService,
            CollaborationRequestAuditTrailService collaborationRequestAuditTrailService,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.affiliationRepository = affiliationRepository;
        this.opportunityRepository = opportunityRepository;
        this.roleRepository = roleRepository;
        this.focusAreaRepository = focusAreaRepository;
        this.applicationRepository = applicationRepository;
        this.invitationRepository = invitationRepository;
        this.projectRepository = projectRepository;
        this.projectInvitationRepository = projectInvitationRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.profileRepository = profileRepository;
        this.emailNotificationService = emailNotificationService;
        this.collaborationRequestAuditTrailService = collaborationRequestAuditTrailService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public OpportunityInvitationResponse createInvitation(
            UUID authenticatedInviterId,
            UUID opportunityId,
            OpportunityInvitationCreateRequest request
    ) {
        ResearchOpportunity preliminaryOpportunity = opportunityRepository
                .findByIdAndCreator_Id(opportunityId, authenticatedInviterId)
                .orElseThrow(this::opportunityNotFound);
        UUID preliminaryLinkedProjectId = preliminaryOpportunity.getResearchProject() == null
                ? null
                : preliminaryOpportunity.getResearchProject().getId();

        UUID inviteeId = request.inviteeUserId();
        if (authenticatedInviterId.equals(inviteeId)) {
            throw conflict("An opportunity creator cannot invite themselves.");
        }

        lockActiveUsersInOrder(authenticatedInviterId, inviteeId);
        validateResearcherRole(authenticatedInviterId);
        validateResearcherRole(inviteeId);

        // Project lifecycle updates lock Project before its Opportunity rows.
        // Keep the same lock order to avoid a Project/Opportunity deadlock.
        ResearchProject linkedProject = null;
        if (preliminaryLinkedProjectId != null) {
            linkedProject = projectRepository.findOwnedByIdForUpdate(
                    preliminaryLinkedProjectId,
                    authenticatedInviterId
            ).orElseThrow(this::opportunityNotFound);
            requireProjectAcceptingRecruitmentMembership(linkedProject);
        }

        Affiliation creatorAffiliation = requireEligibleAffiliationForUpdate(
                authenticatedInviterId,
                preliminaryOpportunity.getCreatorAffiliation().getId()
        );
        Affiliation inviteeAffiliation = requireEligibleAffiliationForUpdate(
                inviteeId,
                null
        );
        requireInviteeProfileDiscoverable(inviteeId);

        ResearchOpportunity opportunity = opportunityRepository
                .findOwnedByIdForUpdate(opportunityId, authenticatedInviterId)
                .orElseThrow(this::opportunityNotFound);
        entityManager.refresh(opportunity, LockModeType.PESSIMISTIC_WRITE);

        if (!opportunity.getCreatorAffiliation().getId().equals(creatorAffiliation.getId())) {
            throw new AccessDeniedException(
                    "The opportunity's original affiliation is no longer current."
            );
        }
        UUID lockedLinkedProjectId = opportunity.getResearchProject() == null
                ? null
                : opportunity.getResearchProject().getId();
        if (!java.util.Objects.equals(preliminaryLinkedProjectId, lockedLinkedProjectId)
                || (linkedProject != null && !linkedProject.getId().equals(lockedLinkedProjectId))) {
            throw conflict("The Opportunity's linked Project changed while the invitation was being created. Refresh and try again.");
        }
        validateOpportunityCanReceiveInvitation(opportunity);

        OpportunityRole role = roleRepository
                .findOwnedByIdForUpdate(request.opportunityRoleId(), opportunityId)
                .orElseThrow(() -> notFound("The selected opportunity role was not found."));
        ensureRoleHasCapacity(role);

        if (invitationRepository.existsByOpportunity_IdAndInvitee_IdAndStatusIn(
                opportunityId,
                inviteeId,
                ACTIVE_INVITATION_STATUSES
        )) {
            throw conflict("This researcher already has a pending or accepted invitation for this opportunity.");
        }

        if (applicationRepository.existsByOpportunity_IdAndApplicant_IdAndStatusIn(
                opportunityId,
                inviteeId,
                ACTIVE_APPLICATION_STATUSES
        )) {
            throw conflict("This researcher already has an active application for this opportunity.");
        }

        // A role-specific invitation is the recruitment path into this Project.
        // Cancel any legacy pending direct Project invite to avoid two inbox
        // actions representing the same potential membership.
        if (linkedProject != null) {
            List<ResearchProjectInvitation> pendingProjectInvitations =
                    projectInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                            linkedProject.getId(), inviteeId);
            for (ResearchProjectInvitation projectInvitation : pendingProjectInvitations) {
                ResearchProjectInvitationStatus previous = projectInvitation.getStatus();
                projectInvitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
                projectInvitation.setRespondedAt(clock.instant());
                ResearchProjectInvitation savedProjectInvitation =
                        projectInvitationRepository.saveAndFlush(projectInvitation);
                collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                        savedProjectInvitation, creatorAffiliation.getUser(), previous,
                        savedProjectInvitation.getStatus(),
                        "Replaced by a role-specific Opportunity invitation.");
                emailNotificationService.queueProjectInvitationCancelled(savedProjectInvitation);
            }
        }

        String message = normalizeOptionalMessage(request.invitationMessage());

        OpportunityInvitation invitation = new OpportunityInvitation();
        invitation.setOpportunity(opportunity);
        invitation.setOpportunityRole(role);
        invitation.setInviter(creatorAffiliation.getUser());
        invitation.setInvitee(inviteeAffiliation.getUser());
        invitation.setInviteeAffiliation(inviteeAffiliation);
        invitation.setInvitationMessage(message);
        invitation.setStatus(OpportunityInvitationStatus.PENDING);
        invitation.setSentAt(clock.instant());

        OpportunityInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                saved, saved.getInviter(), null, saved.getStatus(), saved.getInvitationMessage()
        );
        emailNotificationService.queueInvitationReceived(saved);

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OpportunityInvitationPageResponse getMyInvitations(
            UUID authenticatedInviteeId,
            OpportunityInvitationStatus status,
            int page,
            int size
    ) {
        requireEligibleResearcherForRead(authenticatedInviteeId);
        Page<OpportunityInvitation> invitationPage = invitationRepository
                .findIncomingInvitations(
                        authenticatedInviteeId,
                        status,
                        createPageable(page, size)
                );
        return toPageResponse(invitationPage);
    }

    @Override
    @Transactional(readOnly = true)
    public OpportunityInvitationResponse getMyInvitation(
            UUID authenticatedInviteeId,
            UUID invitationId
    ) {
        requireEligibleResearcherForRead(authenticatedInviteeId);
        OpportunityInvitation invitation = invitationRepository
                .findByIdAndInvitee_Id(invitationId, authenticatedInviteeId)
                .orElseThrow(this::invitationNotFound);
        return toResponse(invitation);
    }

    @Override
    @Transactional(readOnly = true)
    public OpportunityInvitationPageResponse getOpportunityInvitations(
            UUID authenticatedInviterId,
            UUID opportunityId,
            OpportunityInvitationStatus status,
            int page,
            int size
    ) {
        requireEligibleOpportunityOwnerForRead(authenticatedInviterId, opportunityId);
        Page<OpportunityInvitation> invitationPage = invitationRepository
                .findOpportunityInvitations(
                        opportunityId,
                        authenticatedInviterId,
                        status,
                        createPageable(page, size)
                );
        return toPageResponse(invitationPage);
    }

    @Override
    @Transactional
    public OpportunityInvitationResponse decideInvitation(
            UUID authenticatedInviteeId,
            UUID invitationId,
            OpportunityInvitationDecisionRequest request
    ) {
        OpportunityInvitation preliminary = invitationRepository
                .findByIdAndInvitee_Id(invitationId, authenticatedInviteeId)
                .orElseThrow(this::invitationNotFound);

        OpportunityInvitationStatus targetStatus = request.status();
        if (targetStatus != OpportunityInvitationStatus.ACCEPTED
                && targetStatus != OpportunityInvitationStatus.REJECTED) {
            throw badRequest("An invitee may only ACCEPT or REJECT an invitation.");
        }

        UUID inviterId = preliminary.getInviter().getId();
        UUID preliminaryLinkedProjectId = preliminary.getOpportunity().getResearchProject() == null
                ? null
                : preliminary.getOpportunity().getResearchProject().getId();
        ResearchProject linkedProject = null;
        Affiliation inviterAffiliationForDecision = null;
        Affiliation inviteeAffiliationForDecision = null;
        if (targetStatus == OpportunityInvitationStatus.ACCEPTED) {
            lockActiveUsersInOrder(authenticatedInviteeId, inviterId);
            validateResearcherRole(inviterId);
            validateResearcherRole(authenticatedInviteeId);

            // Keep the global lock order: Users -> Project -> Affiliations -> Opportunity.
            if (preliminaryLinkedProjectId != null) {
                linkedProject = projectRepository.findOwnedByIdForUpdate(
                        preliminaryLinkedProjectId,
                        inviterId
                ).orElseThrow(this::opportunityNotFound);
                requireProjectAcceptingRecruitmentMembership(linkedProject);
            }
            inviterAffiliationForDecision = requireEligibleAffiliationForUpdate(
                    inviterId, preliminary.getOpportunity().getCreatorAffiliation().getId());
            inviteeAffiliationForDecision = requireEligibleAffiliationForUpdate(
                    authenticatedInviteeId, preliminary.getInviteeAffiliation().getId());
        } else {
            requireActiveUserForUpdate(authenticatedInviteeId);
            validateResearcherRole(authenticatedInviteeId);
        }

        ResearchOpportunity opportunity = opportunityRepository
                .findByIdForUpdate(preliminary.getOpportunity().getId())
                .orElseThrow(this::opportunityNotFound);
        if (targetStatus == OpportunityInvitationStatus.ACCEPTED) {
            entityManager.refresh(opportunity, LockModeType.PESSIMISTIC_WRITE);
        }

        if (!opportunity.getCreator().getId().equals(inviterId)) {
            throw invitationNotFound();
        }

        if (targetStatus == OpportunityInvitationStatus.ACCEPTED) {
            UUID lockedLinkedProjectId = opportunity.getResearchProject() == null
                    ? null
                    : opportunity.getResearchProject().getId();
            if (!java.util.Objects.equals(preliminaryLinkedProjectId, lockedLinkedProjectId)
                    || (linkedProject != null && !linkedProject.getId().equals(lockedLinkedProjectId))) {
                throw conflict("The Opportunity's linked Project changed while the invitation was being accepted. Refresh and try again.");
            }
        }

        OpportunityRole role = roleRepository
                .findOwnedByIdForUpdate(
                        preliminary.getOpportunityRole().getId(),
                        opportunity.getId()
                )
                .orElseThrow(this::invitationNotFound);

        OpportunityInvitation invitation = invitationRepository
                .findByIdAndInviteeForUpdate(invitationId, authenticatedInviteeId)
                .orElseThrow(this::invitationNotFound);

        if (invitation.getStatus() == targetStatus) {
            return toResponse(invitation);
        }
        if (invitation.getStatus() != OpportunityInvitationStatus.PENDING) {
            throw conflict("Only a pending invitation can be accepted or rejected.");
        }
        OpportunityInvitationStatus previousStatus = invitation.getStatus();
        ResearchProjectMember existingProjectMember = null;
        if (targetStatus == OpportunityInvitationStatus.ACCEPTED && linkedProject != null) {
            existingProjectMember = projectMemberRepository
                    .findCurrentMembershipForUpdate(linkedProject.getId(), authenticatedInviteeId)
                    .orElse(null);
            if (existingProjectMember != null && existingProjectMember.getOpportunityRole() != null) {
                throw conflict("This researcher already has a recruitment role in the linked Project.");
            }
        }

        if (targetStatus == OpportunityInvitationStatus.ACCEPTED) {
            if (inviterAffiliationForDecision == null || inviteeAffiliationForDecision == null) {
                throw new IllegalStateException("Verified affiliations were not locked before accepting the invitation.");
            }
            if (!opportunity.getCreatorAffiliation().getId().equals(inviterAffiliationForDecision.getId())) {
                throw new AccessDeniedException(
                        "The opportunity creator's original DIU affiliation is no longer current."
                );
            }
            if (!invitation.getInviteeAffiliation().getId().equals(inviteeAffiliationForDecision.getId())) {
                throw new AccessDeniedException("The invited DIU affiliation is no longer current and verified.");
            }
            validateOpportunityAcceptableForInvitation(opportunity, linkedProject);
            ensureRoleHasCapacity(role);

            role.setFilledOpenings(role.getFilledOpenings() + 1);
            updateOpportunityFilledStatus(opportunity);
        }

        invitation.setStatus(targetStatus);
        invitation.setRespondedAt(clock.instant());
        OpportunityInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                saved, invitation.getInvitee(), previousStatus, saved.getStatus(), null
        );

        // One Project membership can carry one recruitment role. Clear any
        // legacy pending invitations for another Opportunity linked to this
        // same Project before exposing the accepted membership.
        if (targetStatus == OpportunityInvitationStatus.ACCEPTED && linkedProject != null) {
            List<OpportunityInvitation> pendingRoleInvitations =
                    invitationRepository.findPendingByProjectAndInviteeForUpdate(
                            linkedProject.getId(), authenticatedInviteeId);
            for (OpportunityInvitation pendingRoleInvitation : pendingRoleInvitations) {
                OpportunityInvitationStatus previousPendingStatus = pendingRoleInvitation.getStatus();
                pendingRoleInvitation.setStatus(OpportunityInvitationStatus.CANCELLED);
                pendingRoleInvitation.setRespondedAt(clock.instant());
                OpportunityInvitation cancelledRoleInvitation =
                        invitationRepository.saveAndFlush(pendingRoleInvitation);
                collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                        cancelledRoleInvitation, invitation.getInviter(), previousPendingStatus,
                        cancelledRoleInvitation.getStatus(),
                        "Cancelled because another recruitment role for this Project was accepted.");
                emailNotificationService.queueInvitationCancelled(cancelledRoleInvitation);
            }

            List<ResearchProjectInvitation> pendingDirectInvitations =
                    projectInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                            linkedProject.getId(), authenticatedInviteeId);
            for (ResearchProjectInvitation pendingDirectInvitation : pendingDirectInvitations) {
                ResearchProjectInvitationStatus previousPendingStatus = pendingDirectInvitation.getStatus();
                pendingDirectInvitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
                pendingDirectInvitation.setRespondedAt(clock.instant());
                ResearchProjectInvitation cancelledDirectInvitation =
                        projectInvitationRepository.saveAndFlush(pendingDirectInvitation);
                collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                        cancelledDirectInvitation, invitation.getInviter(), previousPendingStatus,
                        cancelledDirectInvitation.getStatus(),
                        "Cancelled because a role-specific Opportunity invitation was accepted.");
                emailNotificationService.queueProjectInvitationCancelled(cancelledDirectInvitation);
            }
        }

        // An accepted role invitation also joins its researcher to the linked
        // Project workspace. Standalone Opportunities have no Project team.
        // An existing active membership from a direct Project invitation is
        // retained and never duplicated.
        if (targetStatus == OpportunityInvitationStatus.ACCEPTED && linkedProject != null) {
            ResearchProjectMember member = existingProjectMember;
            if (member == null) {
                member = new ResearchProjectMember();
                member.setProject(linkedProject);
                member.setMember(saved.getInvitee());
                member.setMemberAffiliation(saved.getInviteeAffiliation());
                member.setStatus(linkedProject.getStatus() == ResearchProjectStatus.DRAFT
                        ? ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
                        : ResearchProjectMembershipStatus.ACTIVE);
                member.setJoinedAt(clock.instant());
            }
            member.setOpportunity(opportunity);
            member.setOpportunityRole(saved.getOpportunityRole());
            member.setOpportunityInvitation(saved);
            projectMemberRepository.saveAndFlush(member);
        }

        emailNotificationService.queueInvitationDecision(saved);

        return toResponse(saved);
    }

    @Override
    @Transactional
    public OpportunityInvitationResponse cancelInvitation(
            UUID authenticatedInviterId,
            UUID opportunityId,
            UUID invitationId
    ) {
        ResearchOpportunity preliminaryOpportunity = opportunityRepository
                .findByIdAndCreator_Id(opportunityId, authenticatedInviterId)
                .orElseThrow(this::opportunityNotFound);

        requireActiveUserForUpdate(authenticatedInviterId);
        validateResearcherRole(authenticatedInviterId);

        UUID preliminaryProjectId = preliminaryOpportunity.getResearchProject() == null
                ? null : preliminaryOpportunity.getResearchProject().getId();
        ResearchProject linkedProject = null;
        if (preliminaryProjectId != null) {
            // Lock the Project before the Opportunity, matching all recruitment
            // acceptance and publication paths.
            linkedProject = projectRepository.findOwnedByIdForUpdate(
                    preliminaryProjectId, authenticatedInviterId)
                    .orElseThrow(this::opportunityNotFound);
        }

        Affiliation creatorAffiliation = requireEligibleAffiliationForUpdate(
                authenticatedInviterId,
                preliminaryOpportunity.getCreatorAffiliation().getId()
        );

        ResearchOpportunity opportunity = opportunityRepository
                .findOwnedByIdForUpdate(opportunityId, authenticatedInviterId)
                .orElseThrow(this::opportunityNotFound);
        UUID lockedProjectId = opportunity.getResearchProject() == null
                ? null : opportunity.getResearchProject().getId();
        if (!java.util.Objects.equals(preliminaryProjectId, lockedProjectId)) {
            throw conflict("The Opportunity's linked Project changed. Refresh and try again.");
        }
        if (!opportunity.getCreatorAffiliation().getId().equals(creatorAffiliation.getId())) {
            throw new AccessDeniedException(
                    "The opportunity's original affiliation is no longer current."
            );
        }

        OpportunityInvitation invitation = invitationRepository
                .findByIdAndOwnerForUpdate(invitationId, opportunityId, authenticatedInviterId)
                .orElseThrow(this::invitationNotFound);
        if (invitation.getStatus() != OpportunityInvitationStatus.PENDING) {
            throw conflict("Only a pending invitation can be cancelled.");
        }
        OpportunityInvitationStatus previousStatus = invitation.getStatus();

        invitation.setStatus(OpportunityInvitationStatus.CANCELLED);
        invitation.setRespondedAt(clock.instant());
        OpportunityInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                saved, invitation.getInviter(), previousStatus, saved.getStatus(), null
        );
        emailNotificationService.queueInvitationCancelled(saved);

        // Older versions allowed the same researcher to have a separate direct
        // Project invitation and a role-specific Opportunity invitation. When
        // the owner cancels the recruitment invite, cancel any still-pending
        // direct Project invite too so the inbox cannot offer a stale Accept.
        if (linkedProject != null) {
            List<ResearchProjectInvitation> duplicatePendingInvitations =
                    projectInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                            linkedProject.getId(), invitation.getInvitee().getId());
            for (ResearchProjectInvitation projectInvitation : duplicatePendingInvitations) {
                ResearchProjectInvitationStatus projectPrevious = projectInvitation.getStatus();
                projectInvitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
                projectInvitation.setRespondedAt(clock.instant());
                ResearchProjectInvitation cancelledProjectInvitation =
                        projectInvitationRepository.saveAndFlush(projectInvitation);
                collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                        cancelledProjectInvitation, invitation.getInviter(), projectPrevious,
                        cancelledProjectInvitation.getStatus(),
                        "Cancelled together with the linked Opportunity invitation.");
                emailNotificationService.queueProjectInvitationCancelled(cancelledProjectInvitation);
            }
        }
        return toResponse(saved);
    }

    private void requireInviteeProfileDiscoverable(UUID inviteeId) {
        ResearcherProfile profile = profileRepository.findById(inviteeId)
                .orElseThrow(() -> new AccessDeniedException(
                        "The selected researcher does not have a discoverable profile."
                ));
        if (profile.getProfileVisibility() == ProfileVisibility.PRIVATE) {
            throw new AccessDeniedException(
                    "A researcher with a private profile cannot be directly invited through discovery."
            );
        }
    }

    private Affiliation requireEligibleAffiliationForUpdate(
            UUID userId,
            UUID requestedAffiliationId
    ) {
        List<Affiliation> affiliations = affiliationRepository.findAllByUserIdForUpdate(userId);
        for (Affiliation affiliation : affiliations) {
            if (requestedAffiliationId != null
                    && !requestedAffiliationId.equals(affiliation.getId())) {
                continue;
            }
            if (!affiliation.isCurrent()
                    || !DIU_INSTITUTION_CODE.equals(affiliation.getInstitutionCode())
                    || affiliation.getVerificationStatus() != AffiliationVerificationStatus.VERIFIED
                    || affiliation.getVerifiedAt() == null
                    || affiliation.getVerifiedBy() == null) {
                continue;
            }
            validateAffiliationTypeMatchesRole(userId, affiliation);
            boolean verified = affiliationRepository.existsCurrentVerifiedAffiliationById(
                    affiliation.getId(),
                    userId,
                    DIU_INSTITUTION_CODE,
                    AffiliationVerificationStatus.VERIFIED
            );
            if (verified) {
                return affiliation;
            }
        }
        throw new AccessDeniedException(
                "A current Admin-verified DIU Student or Faculty affiliation is required."
        );
    }

    private void validateAffiliationTypeMatchesRole(UUID userId, Affiliation affiliation) {
        boolean matches =
                (affiliation.getAffiliationType() == AffiliationType.STUDENT
                        && userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT"))
                || (affiliation.getAffiliationType() == AffiliationType.FACULTY
                        && userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY"));
        if (!matches) {
            throw new AccessDeniedException(
                    "The verified affiliation type does not match the researcher's account role."
            );
        }
    }

    private void validateResearcherRole(UUID userId) {
        if (userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")) {
            throw new AccessDeniedException(
                    "Administrator accounts cannot create, receive or manage collaboration invitations."
            );
        }
        boolean student = userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT");
        boolean faculty = userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY");
        if (!student && !faculty) {
            throw new AccessDeniedException("Only Student and Faculty accounts can use collaboration invitations.");
        }
    }

    private User requireActiveUserForUpdate(UUID userId) {
        return userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException(
                        "An active Student or Faculty account is required."
                ));
    }

    private void lockActiveUsersInOrder(UUID firstUserId, UUID secondUserId) {
        List<UUID> userIds = new ArrayList<>(List.of(firstUserId, secondUserId));
        userIds = userIds.stream()
                .distinct()
                .sorted(Comparator.comparing(UUID::toString))
                .toList();
        for (UUID userId : userIds) {
            requireActiveUserForUpdate(userId);
        }
    }

    private void requireEligibleResearcherForRead(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(ProfileFlowException::userNotFound);
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException("Only active accounts can access invitations.");
        }
        validateResearcherRole(userId);
        if (!affiliationRepository.existsCurrentVerifiedAffiliation(
                userId,
                DIU_INSTITUTION_CODE,
                AffiliationVerificationStatus.VERIFIED
        )) {
            throw new AccessDeniedException("A current Admin-verified DIU affiliation is required.");
        }
    }

    private void requireEligibleOpportunityOwnerForRead(UUID ownerId, UUID opportunityId) {
        ResearchOpportunity opportunity = opportunityRepository
                .findByIdAndCreator_Id(opportunityId, ownerId)
                .orElseThrow(this::opportunityNotFound);
        User owner = userRepository.findById(ownerId)
                .orElseThrow(ProfileFlowException::userNotFound);
        if (owner.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException("Only active accounts can manage invitations.");
        }
        validateResearcherRole(ownerId);
        Affiliation creatorAffiliation = affiliationRepository
                .findById(opportunity.getCreatorAffiliation().getId())
                .orElseThrow(this::opportunityNotFound);
        if (!creatorAffiliation.getUser().getId().equals(ownerId)
                || !creatorAffiliation.isCurrent()
                || !affiliationRepository.existsCurrentVerifiedAffiliationById(
                        creatorAffiliation.getId(),
                        ownerId,
                        DIU_INSTITUTION_CODE,
                        AffiliationVerificationStatus.VERIFIED
                )) {
            throw new AccessDeniedException(
                    "The opportunity's original current Admin-verified DIU affiliation is required."
            );
        }
    }

    private void validateOpportunityCanReceiveInvitation(ResearchOpportunity opportunity) {
        if (opportunity.getModerationStatus() != OpportunityModerationStatus.VISIBLE) {
            throw conflict("Administrative moderation currently prevents new Opportunity invitations.");
        }
        if (opportunity.getStatus() != OpportunityStatus.DRAFT
                && opportunity.getStatus() != OpportunityStatus.OPEN) {
            throw conflict("Only DRAFT or OPEN opportunities can receive invitations.");
        }
        if (opportunity.getStatus() == OpportunityStatus.OPEN) {
            validateOpportunityOpenForInvitation(opportunity);
        }
    }

    private void requireProjectAcceptingRecruitmentMembership(ResearchProject project) {
        if (project.getStatus() != ResearchProjectStatus.DRAFT
                && project.getStatus() != ResearchProjectStatus.ACTIVE) {
            throw conflict("The linked Project must be DRAFT or ACTIVE to receive recruitment members.");
        }
    }

    private void validateOpportunityAcceptableForInvitation(
            ResearchOpportunity opportunity, ResearchProject linkedProject
    ) {
        if (opportunity.getModerationStatus() != OpportunityModerationStatus.VISIBLE) {
            throw conflict("This Opportunity is currently hidden by an Administrator; the invitation cannot be accepted.");
        }
        // Draft role invitations can be accepted before public recruitment is
        // published. A Draft Project grants preview-only membership; an already
        // Active Project grants normal membership because its workspace is open.
        if (opportunity.getStatus() == OpportunityStatus.DRAFT) {
            if (linkedProject == null || (linkedProject.getStatus() != ResearchProjectStatus.DRAFT
                    && linkedProject.getStatus() != ResearchProjectStatus.ACTIVE)) {
                throw conflict("A draft Opportunity invitation can be accepted only for a linked Draft or Active Project.");
            }
            if (opportunity.getVisibility() == null
                    || opportunity.getConfidentialityLevel() == null) {
                throw conflict("The opportunity's visibility policy is incomplete.");
            }
            return;
        }
        validateOpportunityOpenForInvitation(opportunity);
    }

    private void validateOpportunityOpenForInvitation(ResearchOpportunity opportunity) {
        if (opportunity.getStatus() != OpportunityStatus.OPEN) {
            throw conflict("Only OPEN opportunities can be accepted unless they are invitations for a linked Draft Project.");
        }
        Instant deadline = opportunity.getApplicationDeadlineAt();
        if (deadline == null || !deadline.isAfter(clock.instant())) {
            throw conflict("The opportunity's application deadline has passed.");
        }
        // Unlike public applications, direct invitations may explicitly share
        // a PRIVATE/CONFIDENTIAL/RESTRICTED opportunity with this invitee.
        if (opportunity.getVisibility() == null
                || opportunity.getConfidentialityLevel() == null) {
            throw conflict("The opportunity's visibility policy is incomplete.");
        }
    }

    private void ensureRoleHasCapacity(OpportunityRole role) {
        if (role.getFilledOpenings() >= role.getOpeningsTotal()) {
            throw conflict("The selected opportunity role has no remaining openings.");
        }
    }

    private void updateOpportunityFilledStatus(ResearchOpportunity opportunity) {
        List<OpportunityRole> roles = roleRepository
                .findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(opportunity.getId());
        boolean everyRoleFilled = !roles.isEmpty()
                && roles.stream().allMatch(role -> role.getFilledOpenings() >= role.getOpeningsTotal());
        if (everyRoleFilled && opportunity.getStatus() == OpportunityStatus.OPEN) {
            opportunity.setStatus(OpportunityStatus.FILLED);
        }
    }

    private Pageable createPageable(int page, int size) {
        if (page < 0) {
            throw badRequest("Page must be zero or greater.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest("Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.desc("sentAt"), Sort.Order.desc("id"))
        );
    }

    private OpportunityInvitationPageResponse toPageResponse(Page<OpportunityInvitation> page) {
        List<OpportunityInvitation> content = page.getContent();
        if (content.isEmpty()) {
            return new OpportunityInvitationPageResponse(
                    List.of(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages(),
                    page.isFirst(), page.isLast()
            );
        }

        List<UUID> opportunityIds = content.stream()
                .map(invitation -> invitation.getOpportunity().getId())
                .distinct()
                .toList();
        List<UUID> userIds = content.stream()
                .flatMap(invitation -> java.util.stream.Stream.of(
                        invitation.getInviter().getId(), invitation.getInvitee().getId()
                ))
                .distinct()
                .toList();

        Map<UUID, List<OpportunityRole>> rolesByOpportunity = roleRepository
                .findAllForOpportunities(opportunityIds)
                .stream()
                .collect(Collectors.groupingBy(
                        role -> role.getOpportunity().getId(),
                        HashMap::new,
                        Collectors.toList()
                ));
        Map<UUID, List<OpportunityFocusArea>> focusByOpportunity = focusAreaRepository
                .findAllForOpportunities(opportunityIds)
                .stream()
                .collect(Collectors.groupingBy(
                        focus -> focus.getOpportunity().getId(),
                        HashMap::new,
                        Collectors.toList()
                ));
        Map<UUID, ResearcherProfile> profilesByUser = profileRepository
                .findAllByUserIdIn(userIds)
                .stream()
                .collect(Collectors.toMap(
                        ResearcherProfile::getUserId,
                        profile -> profile,
                        (first, ignored) -> first,
                        HashMap::new
                ));

        List<OpportunityInvitationResponse> responses = content.stream()
                .map(invitation -> toResponse(
                        invitation,
                        profilesByUser,
                        rolesByOpportunity.getOrDefault(
                                invitation.getOpportunity().getId(), List.of()
                        ),
                        focusByOpportunity.getOrDefault(
                                invitation.getOpportunity().getId(), List.of()
                        )
                ))
                .toList();

        return new OpportunityInvitationPageResponse(
                responses,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }

    private OpportunityInvitationResponse toResponse(OpportunityInvitation invitation) {
        UUID opportunityId = invitation.getOpportunity().getId();
        List<OpportunityRole> roles = roleRepository
                .findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(opportunityId);
        List<OpportunityFocusArea> focusAreas = focusAreaRepository
                .findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(opportunityId);
        List<UUID> participantIds = List.of(
                invitation.getInviter().getId(),
                invitation.getInvitee().getId()
        );
        Map<UUID, ResearcherProfile> profiles = profileRepository
                .findAllByUserIdIn(participantIds)
                .stream()
                .collect(Collectors.toMap(
                        ResearcherProfile::getUserId,
                        profile -> profile,
                        (first, ignored) -> first,
                        HashMap::new
                ));
        return toResponse(invitation, profiles, roles, focusAreas);
    }

    private OpportunityInvitationResponse toResponse(
            OpportunityInvitation invitation,
            Map<UUID, ResearcherProfile> profiles,
            List<OpportunityRole> roles,
            List<OpportunityFocusArea> focusAreas
    ) {
        User inviter = invitation.getInviter();
        User invitee = invitation.getInvitee();
        ResearchOpportunity opportunity = invitation.getOpportunity();
        Affiliation creatorAffiliation = opportunity.getCreatorAffiliation();

        List<OpportunityDiscoveryResponse.RequirementItem> allRequirements =
                focusAreas.stream()
                        .map(this::toRequirementItem)
                        .toList();

        List<OpportunityDiscoveryResponse.RoleItem> roleItems = roles.stream()
                .map(role -> new OpportunityDiscoveryResponse.RoleItem(
                        role.getId(),
                        role.getRoleName(),
                        role.getDescription(),
                        role.getResponsibilities(),
                        role.getOpeningsTotal(),
                        role.getFilledOpenings(),
                        role.getDisplayOrder(),
                        focusAreas.stream()
                                .filter(focus -> focus.getOpportunityRole() != null
                                        && focus.getOpportunityRole().getId().equals(role.getId()))
                                .map(this::toRequirementItem)
                                .toList()
                ))
                .toList();

        ResearcherProfile creatorProfile = profiles.get(inviter.getId());
        String creatorDisplayName = displayName(creatorProfile, inviter);
        OpportunityInvitationResponse.OpportunityDetails details =
                new OpportunityInvitationResponse.OpportunityDetails(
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
                        opportunity.getVisibility(),
                        opportunity.getStatus(),
                        opportunity.getPublishedAt(),
                        opportunity.getResearchProject() != null,
                        inviter.getUsername(),
                        creatorDisplayName,
                        creatorAffiliation.getDepartmentName(),
                        creatorAffiliation.getProgramName(),
                        allRequirements,
                        roleItems
                );

        return new OpportunityInvitationResponse(
                invitation.getId(),
                invitation.getStatus(),
                invitation.getInvitationMessage(),
                invitation.getSentAt(),
                invitation.getRespondedAt(),
                inviter.getId(),
                inviter.getUsername(),
                creatorDisplayName,
                invitee.getId(),
                invitee.getUsername(),
                displayName(profiles.get(invitee.getId()), invitee),
                invitation.getOpportunityRole().getId(),
                invitation.getOpportunityRole().getRoleName(),
                details
        );
    }

    private OpportunityDiscoveryResponse.RequirementItem toRequirementItem(
            OpportunityFocusArea focusArea
    ) {
        return new OpportunityDiscoveryResponse.RequirementItem(
                focusArea.getId(),
                focusArea.getOpportunityRole() == null
                        ? null
                        : focusArea.getOpportunityRole().getId(),
                focusArea.getRequirementType(),
                focusArea.getName(),
                focusArea.getDisplayOrder()
        );
    }

    private String displayName(ResearcherProfile profile, User user) {
        if (profile == null) {
            return user.getUsername();
        }
        if (profile.getProfileVisibility() == ProfileVisibility.PRIVATE) {
            return "Private researcher";
        }
        return profile.getDisplayName();
    }

    private String normalizeOptionalMessage(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String normalized = message.trim();
        if (normalized.length() > 1500) {
            throw badRequest("Invitation message cannot exceed 1500 characters.");
        }
        return normalized;
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    private ResponseStatusException opportunityNotFound() {
        return notFound("Research opportunity not found.");
    }

    private ResponseStatusException invitationNotFound() {
        return notFound("Opportunity invitation not found.");
    }
}
