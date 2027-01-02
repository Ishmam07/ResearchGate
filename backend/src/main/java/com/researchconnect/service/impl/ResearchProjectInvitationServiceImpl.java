package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.dto.ResearchProjectInvitationDecisionRequest;
import com.researchconnect.dto.ResearchProjectInvitationPageResponse;
import com.researchconnect.dto.ResearchProjectInvitationResponse;
import com.researchconnect.dto.ResearchProjectMemberResponse;
import com.researchconnect.dto.ResearchProjectTeamResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.OpportunityRole;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.OpportunityInvitationRepository;
import com.researchconnect.repository.OpportunityRoleRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.ResearchProjectInvitationRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.CollaborationEmailNotificationService;
import com.researchconnect.service.ResearchProjectInvitationService;
import com.researchconnect.service.ResearchProjectCollaborationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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

@Service
public class ResearchProjectInvitationServiceImpl implements ResearchProjectInvitationService {

    private static final String DIU_INSTITUTION_CODE = "DIU";
    private static final int MAX_PAGE_SIZE = 50;

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final AffiliationRepository affiliationRepository;
    private final ResearcherProfileRepository profileRepository;
    private final ResearchProjectRepository projectRepository;
    private final ResearchOpportunityRepository opportunityRepository;
    private final OpportunityRoleRepository opportunityRoleRepository;
    private final OpportunityApplicationRepository applicationRepository;
    private final OpportunityInvitationRepository opportunityInvitationRepository;
    private final ResearchProjectInvitationRepository invitationRepository;
    private final ResearchProjectMemberRepository memberRepository;
    private final CollaborationEmailNotificationService emailNotificationService;
    private final CollaborationRequestAuditTrailService collaborationRequestAuditTrailService;
    private final ResearchProjectCollaborationService projectCollaborationService;
    private final Clock clock;

    public ResearchProjectInvitationServiceImpl(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            AffiliationRepository affiliationRepository,
            ResearcherProfileRepository profileRepository,
            ResearchProjectRepository projectRepository,
            ResearchOpportunityRepository opportunityRepository,
            OpportunityRoleRepository opportunityRoleRepository,
            OpportunityApplicationRepository applicationRepository,
            OpportunityInvitationRepository opportunityInvitationRepository,
            ResearchProjectInvitationRepository invitationRepository,
            ResearchProjectMemberRepository memberRepository,
            CollaborationEmailNotificationService emailNotificationService,
            CollaborationRequestAuditTrailService collaborationRequestAuditTrailService,
            ResearchProjectCollaborationService projectCollaborationService,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.affiliationRepository = affiliationRepository;
        this.profileRepository = profileRepository;
        this.projectRepository = projectRepository;
        this.opportunityRepository = opportunityRepository;
        this.opportunityRoleRepository = opportunityRoleRepository;
        this.applicationRepository = applicationRepository;
        this.opportunityInvitationRepository = opportunityInvitationRepository;
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.emailNotificationService = emailNotificationService;
        this.collaborationRequestAuditTrailService = collaborationRequestAuditTrailService;
        this.projectCollaborationService = projectCollaborationService;
        this.clock = clock;
    }

    @Override
    @Transactional
    public ResearchProjectInvitationResponse createInvitation(
            UUID ownerId,
            UUID projectId,
            ResearchProjectInvitationCreateRequest request
    ) {
        if (request == null || request.inviteeUserId() == null) {
            throw badRequest("An invitee is required.");
        }
        UUID inviteeId = request.inviteeUserId();
        if (ownerId.equals(inviteeId)) {
            throw badRequest("A Project owner cannot invite themselves as a member.");
        }

        lockActiveResearchersInOrder(ownerId, inviteeId);
        ResearchProject project = projectRepository.findOwnedByIdForUpdate(projectId, ownerId)
                .orElseThrow(this::projectNotFound);
        ensureRecruitmentAndInvitationsAllowed(project);
        // Project ownership remains identity-based after creation. The invited
        // researcher, however, must have a current Admin-verified DIU affiliation.
        requireDiscoverableProfile(ownerId, inviteeId);
        Affiliation inviteeAffiliation = requireEligibleAffiliationForUpdate(inviteeId, null);

        if (memberRepository.existsByProject_IdAndMember_IdAndStatusIn(
                projectId, inviteeId,
                List.of(ResearchProjectMembershipStatus.ACTIVE,
                        ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH))) {
            throw conflict("This researcher already has a current Project membership.");
        }
        if (invitationRepository.existsByProject_IdAndInvitee_IdAndStatus(
                projectId, inviteeId, ResearchProjectInvitationStatus.PENDING)) {
            throw conflict("A pending invitation already exists for this researcher.");
        }
        if (!opportunityInvitationRepository.findPendingByProjectAndInviteeForUpdate(
                projectId, inviteeId).isEmpty()) {
            throw conflict("A role-specific Opportunity invitation is already pending. Accept or decline that invitation instead of creating a separate Project invitation.");
        }

        ResearchProjectInvitation invitation = new ResearchProjectInvitation();
        invitation.setProject(project);
        invitation.setInviter(project.getOwner());
        invitation.setInvitee(userRepository.getReferenceById(inviteeId));
        invitation.setInviteeAffiliation(inviteeAffiliation);
        invitation.setInvitationMessage(normalizeOptionalMessage(request.invitationMessage()));
        invitation.setStatus(ResearchProjectInvitationStatus.PENDING);
        invitation.setSentAt(clock.instant());

        ResearchProjectInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                saved, saved.getInviter(), null, saved.getStatus(), saved.getInvitationMessage()
        );
        emailNotificationService.queueProjectInvitationReceived(saved);
        return toResponse(saved, profileMap(List.of(ownerId, inviteeId)));
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectInvitationPageResponse getMyInvitations(
            UUID inviteeId,
            ResearchProjectInvitationStatus status,
            int page,
            int size
    ) {
        // Active researchers may inspect and reject historical invitations even
        // when their DIU affiliation is no longer current. ACCEPT is revalidated.
        requireActiveResearcherForRead(inviteeId);
        Page<ResearchProjectInvitation> result = invitationRepository.findIncomingInvitations(
                inviteeId, status, pageable(page, size)
        );
        return toPageResponse(result);
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectInvitationPageResponse getProjectInvitations(
            UUID ownerId,
            UUID projectId,
            ResearchProjectInvitationStatus status,
            int page,
            int size
    ) {
        requireActiveResearcherForRead(ownerId);
        projectRepository.findByIdAndOwner_Id(projectId, ownerId).orElseThrow(this::projectNotFound);
        Page<ResearchProjectInvitation> result = invitationRepository.findProjectInvitations(
                projectId, ownerId, status, pageable(page, size)
        );
        return toPageResponse(result);
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectInvitationPageResponse getSentInvitations(
            UUID ownerId,
            ResearchProjectInvitationStatus status,
            int page,
            int size
    ) {
        requireActiveResearcherForRead(ownerId);

        Page<ResearchProjectInvitation> result =
                invitationRepository.findSentInvitations(
                        ownerId,
                        status,
                        pageable(page, size)
                );

        return toPageResponse(result);
    }


    @Override
    @Transactional
    public ResearchProjectInvitationResponse decideInvitation(
            UUID inviteeId,
            UUID invitationId,
            ResearchProjectInvitationDecisionRequest request
    ) {
        ResearchProjectInvitation preliminary = invitationRepository
                .findByIdAndInvitee_Id(invitationId, inviteeId)
                .orElseThrow(this::invitationNotFound);
        ResearchProjectInvitationStatus target = request == null ? null : request.status();
        if (target != ResearchProjectInvitationStatus.ACCEPTED
                && target != ResearchProjectInvitationStatus.REJECTED) {
            throw badRequest("An invitee may only ACCEPT or REJECT a Project invitation.");
        }

        UUID ownerId = preliminary.getInviter().getId();
        if (target == ResearchProjectInvitationStatus.ACCEPTED) {
            lockActiveResearchersInOrder(inviteeId, ownerId);
        } else {
            requireActiveResearcherForUpdate(inviteeId);
        }

        ResearchProject project = projectRepository.findOwnedByIdForUpdate(
                preliminary.getProject().getId(), ownerId
        ).orElseThrow(this::invitationNotFound);

        ResearchProjectInvitation invitation = invitationRepository
                .findByIdAndInviteeForUpdate(invitationId, inviteeId)
                .orElseThrow(this::invitationNotFound);

        if (invitation.getStatus() == target) {
            return toResponse(invitation, profileMap(List.of(ownerId, inviteeId)));
        }
        if (invitation.getStatus() != ResearchProjectInvitationStatus.PENDING) {
            throw conflict("Only a pending Project invitation can be accepted or rejected.");
        }
        ResearchProjectInvitationStatus previousStatus = invitation.getStatus();

        if (target == ResearchProjectInvitationStatus.ACCEPTED) {
            ensureRecruitmentAndInvitationsAllowed(project);
            Affiliation verifiedAffiliation = requireEligibleAffiliationForUpdate(
                    inviteeId, invitation.getInviteeAffiliation().getId()
            );
            if (!verifiedAffiliation.getId().equals(invitation.getInviteeAffiliation().getId())) {
                throw new AccessDeniedException("The invited DIU affiliation is no longer current and verified.");
            }
            if (memberRepository.existsByProject_IdAndMember_IdAndStatusIn(
                    project.getId(), inviteeId,
                    List.of(ResearchProjectMembershipStatus.ACTIVE,
                            ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH))) {
                throw conflict("This researcher is already an active Project member.");
            }

            ResearchProjectMember member = new ResearchProjectMember();
            member.setProject(project);
            member.setMember(invitation.getInvitee());
            member.setMemberAffiliation(verifiedAffiliation);
            member.setInvitation(invitation);
            member.setStatus(project.getStatus() == ResearchProjectStatus.DRAFT
                    ? ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH
                    : ResearchProjectMembershipStatus.ACTIVE);
            member.setJoinedAt(clock.instant());
            memberRepository.saveAndFlush(member);
        }

        invitation.setStatus(target);
        invitation.setRespondedAt(clock.instant());
        ResearchProjectInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                saved, invitation.getInvitee(), previousStatus, saved.getStatus(), null
        );
        emailNotificationService.queueProjectInvitationDecision(saved);
        return toResponse(saved, profileMap(List.of(ownerId, inviteeId)));
    }

    @Override
    @Transactional
    public ResearchProjectInvitationResponse cancelInvitation(
            UUID ownerId,
            UUID projectId,
            UUID invitationId
    ) {
        requireActiveResearcherForUpdate(ownerId);
        ResearchProject project = projectRepository.findOwnedByIdForUpdate(projectId, ownerId)
                .orElseThrow(this::projectNotFound);
        ResearchProjectInvitation invitation = invitationRepository
                .findByIdAndOwnerForUpdate(invitationId, projectId, ownerId)
                .orElseThrow(this::invitationNotFound);
        if (invitation.getStatus() != ResearchProjectInvitationStatus.PENDING) {
            throw conflict("Only a pending Project invitation can be cancelled.");
        }
        ResearchProjectInvitationStatus previousStatus = invitation.getStatus();
        invitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
        invitation.setRespondedAt(clock.instant());
        ResearchProjectInvitation saved = invitationRepository.saveAndFlush(invitation);
        collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                saved, invitation.getInviter(), previousStatus, saved.getStatus(), null
        );
        emailNotificationService.queueProjectInvitationCancelled(saved);
        return toResponse(saved, profileMap(List.of(ownerId, invitation.getInvitee().getId())));
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectTeamResponse getProjectTeam(UUID userId, UUID projectId) {
        requireActiveResearcherForRead(userId);
        ResearchProject project = projectRepository.findReadableById(projectId, userId)
                .orElseThrow(this::projectNotFound);
        List<ResearchProjectMember> members = memberRepository.findCurrentMembersByProjectId(projectId);
        List<UUID> users = new ArrayList<>();
        users.add(project.getOwner().getId());
        members.forEach(member -> users.add(member.getMember().getId()));
        Map<UUID, ResearcherProfile> profiles = profileMap(users);
        List<ResearchProjectMemberResponse> responses = members.stream()
                .map(member -> toMemberResponse(member, profiles))
                .toList();
        return new ResearchProjectTeamResponse(
                project.getId(), project.getTitle(), project.getOwner().getId(),
                project.getOwner().getUsername(), displayName(profiles, project.getOwner().getId()),
                avatarUrl(profiles, project.getOwner().getId()), responses
        );
    }

    @Override
    @Transactional
    public ResearchProjectMemberResponse removeMember(UUID ownerId, UUID projectId, UUID memberId) {
        requireActiveResearcherForUpdate(ownerId);

        // The Project row serializes recruitment acceptance against removal.
        // Read the member's source IDs only after acquiring this lock, then
        // follow the acceptance lock order: Project -> Opportunity -> Role ->
        // originating request -> membership.
        ResearchProject project = projectRepository.findOwnedByIdForUpdate(projectId, ownerId)
                .orElseThrow(this::projectNotFound);
        ResearchProjectMember preliminaryMember = memberRepository
                .findByIdAndProject_IdAndStatusIn(
                        memberId, projectId,
                        List.of(ResearchProjectMembershipStatus.ACTIVE,
                                ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH))
                .orElseThrow(this::memberNotFound);
        if (preliminaryMember.getMember().getId().equals(ownerId)) {
            throw conflict("The Project owner is not managed as a team member.");
        }

        ResearchOpportunity lockedOpportunity = null;
        OpportunityRole lockedRole = null;
        if (preliminaryMember.getOpportunity() != null) {
            lockedOpportunity = opportunityRepository.findByIdForUpdate(
                    preliminaryMember.getOpportunity().getId())
                    .orElseThrow(this::projectNotFound);
            if (preliminaryMember.getOpportunityRole() != null) {
                lockedRole = opportunityRoleRepository.findOwnedByIdForUpdate(
                        preliminaryMember.getOpportunityRole().getId(), lockedOpportunity.getId())
                        .orElseThrow(this::memberNotFound);
            }
        }

        OpportunityApplication lockedApplication = null;
        if (preliminaryMember.getApplication() != null) {
            lockedApplication = applicationRepository.findByIdForUpdate(
                    preliminaryMember.getApplication().getId())
                    .orElseThrow(this::memberNotFound);
        }

        OpportunityInvitation lockedOpportunityInvitation = null;
        if (preliminaryMember.getOpportunityInvitation() != null) {
            lockedOpportunityInvitation = opportunityInvitationRepository.findByIdAndOwnerForUpdate(
                    preliminaryMember.getOpportunityInvitation().getId(),
                    preliminaryMember.getOpportunity().getId(), ownerId)
                    .orElseThrow(this::memberNotFound);
        }

        ResearchProjectInvitation lockedProjectInvitation = null;
        if (preliminaryMember.getInvitation() != null) {
            lockedProjectInvitation = invitationRepository.findByIdAndOwnerForUpdate(
                    preliminaryMember.getInvitation().getId(), projectId, ownerId)
                    .orElseThrow(this::memberNotFound);
        }

        ResearchProjectMember member = memberRepository.findCurrentMemberForUpdate(memberId, projectId)
                .orElseThrow(this::memberNotFound);
        if (member.getMember().getId().equals(ownerId)) {
            throw conflict("The Project owner is not managed as a team member.");
        }

        Instant removedAt = clock.instant();
        boolean recruitmentCapacityReleased = false;

        if (lockedApplication != null
                && lockedApplication.getStatus() == OpportunityApplicationStatus.ACCEPTED) {
            OpportunityApplicationStatus previous = lockedApplication.getStatus();
            lockedApplication.setStatus(OpportunityApplicationStatus.REMOVED);
            lockedApplication.setReviewedAt(removedAt);
            lockedApplication.setReviewedBy(project.getOwner());
            lockedApplication.setDecisionNote("Removed from the Project by the owner.");
            OpportunityApplication savedApplication = applicationRepository.saveAndFlush(lockedApplication);
            collaborationRequestAuditTrailService.recordApplicationTransition(
                    savedApplication, project.getOwner(), previous, savedApplication.getStatus(),
                    savedApplication.getDecisionNote());
            emailNotificationService.queueApplicationStatusChanged(savedApplication);
            recruitmentCapacityReleased = true;
        }

        if (lockedOpportunityInvitation != null
                && lockedOpportunityInvitation.getStatus() == OpportunityInvitationStatus.ACCEPTED) {
            OpportunityInvitationStatus previous = lockedOpportunityInvitation.getStatus();
            lockedOpportunityInvitation.setStatus(OpportunityInvitationStatus.REMOVED);
            lockedOpportunityInvitation.setRespondedAt(removedAt);
            OpportunityInvitation savedOpportunityInvitation = opportunityInvitationRepository
                    .saveAndFlush(lockedOpportunityInvitation);
            collaborationRequestAuditTrailService.recordOpportunityInvitationTransition(
                    savedOpportunityInvitation, project.getOwner(), previous,
                    savedOpportunityInvitation.getStatus(), "Collaborator removed from the Project.");
            recruitmentCapacityReleased = true;
        }

        if (lockedProjectInvitation != null
                && lockedProjectInvitation.getStatus() == ResearchProjectInvitationStatus.ACCEPTED) {
            ResearchProjectInvitationStatus previous = lockedProjectInvitation.getStatus();
            lockedProjectInvitation.setStatus(ResearchProjectInvitationStatus.REMOVED);
            lockedProjectInvitation.setRespondedAt(removedAt);
            ResearchProjectInvitation savedProjectInvitation = invitationRepository
                    .saveAndFlush(lockedProjectInvitation);
            collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                    savedProjectInvitation, project.getOwner(), previous,
                    savedProjectInvitation.getStatus(), "Collaborator removed from the Project.");
        }

        if (member.getOpportunityRole() != null) {
            if (!recruitmentCapacityReleased || lockedRole == null || lockedOpportunity == null
                    || lockedRole.getFilledOpenings() < 1) {
                throw new IllegalStateException("The accepted recruitment role capacity is inconsistent with Project membership.");
            }
            lockedRole.setFilledOpenings(lockedRole.getFilledOpenings() - 1);
            opportunityRoleRepository.saveAndFlush(lockedRole);

            // A FILLED campaign becomes OPEN again only when its deadline is
            // still in the future. DRAFT and PAUSED campaigns keep their state.
            if (lockedOpportunity.getStatus() == OpportunityStatus.FILLED
                    && lockedOpportunity.getApplicationDeadlineAt() != null
                    && lockedOpportunity.getApplicationDeadlineAt().isAfter(removedAt)) {
                boolean hasCapacity = opportunityRoleRepository
                        .findAllByOpportunity_IdOrderByDisplayOrderAscIdAsc(lockedOpportunity.getId())
                        .stream()
                        .anyMatch(role -> role.getFilledOpenings() < role.getOpeningsTotal());
                if (hasCapacity) {
                    lockedOpportunity.setStatus(OpportunityStatus.OPEN);
                    opportunityRepository.saveAndFlush(lockedOpportunity);
                }
            }
        }

        member.setStatus(ResearchProjectMembershipStatus.REMOVED);
        member.setRemovedAt(removedAt);
        ResearchProjectMember saved = memberRepository.saveAndFlush(member);

        // Reassign open work to the Owner before access is revoked completely.
        projectCollaborationService.handleMemberRemoved(
                ownerId, projectId, saved.getMember().getId()
        );
        emailNotificationService.queueProjectUpdate(
                com.researchconnect.enums.CollaborationEmailEventType.PROJECT_MEMBER_REMOVED,
                saved.getMember(), project.getOwner(), project,
                "MEMBERSHIP", saved.getId(), "Project team membership", "REMOVED", null
        );
        return toMemberResponse(saved, profileMap(List.of(saved.getMember().getId())));
    }

    @Override
    @Transactional
    public void cancelPendingInvitationsForProject(UUID projectId) {
        List<ResearchProjectInvitation> pending = invitationRepository.findPendingByProjectForUpdate(projectId);
        for (ResearchProjectInvitation invitation : pending) {
            ResearchProjectInvitationStatus previousStatus = invitation.getStatus();
            invitation.setStatus(ResearchProjectInvitationStatus.CANCELLED);
            invitation.setRespondedAt(clock.instant());
            ResearchProjectInvitation saved = invitationRepository.save(invitation);
            collaborationRequestAuditTrailService.recordProjectInvitationTransition(
                    saved, saved.getProject().getOwner(), previousStatus,
                    saved.getStatus(), null
            );
            emailNotificationService.queueProjectInvitationCancelled(saved);
        }
    }

    private void ensureRecruitmentAndInvitationsAllowed(ResearchProject project) {
        if (project.getStatus() != ResearchProjectStatus.DRAFT
                && project.getStatus() != ResearchProjectStatus.ACTIVE) {
            throw conflict("Project invitations can only be sent or accepted while the Project is DRAFT or ACTIVE.");
        }
    }

    private void lockActiveResearchersInOrder(UUID... userIds) {
        List<UUID> ordered = java.util.Arrays.stream(userIds)
                .distinct().sorted(Comparator.comparing(UUID::toString)).toList();
        for (UUID userId : ordered) {
            requireActiveResearcherForUpdate(userId);
        }
    }

    private User requireActiveResearcherForUpdate(UUID userId) {
        User user = userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("An active Student or Faculty account is required."));
        validateResearcherRole(userId);
        return user;
    }

    private void requireActiveResearcherForRead(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("An active Student or Faculty account is required."));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException("An active Student or Faculty account is required.");
        }
        validateResearcherRole(userId);
    }

    private void validateResearcherRole(UUID userId) {
        if (userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")) {
            throw new AccessDeniedException("Administrator accounts cannot manage Project invitations or membership.");
        }
        boolean student = userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT");
        boolean faculty = userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY");
        if (!student && !faculty) {
            throw new AccessDeniedException("Only Student and Faculty accounts can manage Project invitations or membership.");
        }
    }

    private void requireDiscoverableProfile(UUID inviterId, UUID inviteeId) {
        ResearcherProfile profile = profileRepository.findById(inviteeId)
                .orElseThrow(() -> new AccessDeniedException("The selected researcher does not have a discoverable profile."));
        if (profile.getProfileVisibility() == ProfileVisibility.PRIVATE) {
            throw new AccessDeniedException("A researcher with a private profile cannot be directly invited.");
        }
        if (profile.getProfileVisibility() == ProfileVisibility.CAMPUS
                && !affiliationRepository.existsCurrentVerifiedAffiliation(
                        inviterId, DIU_INSTITUTION_CODE, AffiliationVerificationStatus.VERIFIED
                )) {
            throw new AccessDeniedException(
                    "A current Admin-verified DIU affiliation is required to invite a campus-visible researcher."
            );
        }
    }

    private Affiliation requireEligibleAffiliationForUpdate(UUID userId, UUID requestedAffiliationId) {
        List<Affiliation> affiliations = affiliationRepository.findAllByUserIdForUpdate(userId);
        for (Affiliation affiliation : affiliations) {
            if (requestedAffiliationId != null && !requestedAffiliationId.equals(affiliation.getId())) continue;
            if (!affiliation.isCurrent()
                    || !DIU_INSTITUTION_CODE.equals(affiliation.getInstitutionCode())
                    || affiliation.getVerificationStatus() != AffiliationVerificationStatus.VERIFIED
                    || affiliation.getVerifiedAt() == null || affiliation.getVerifiedBy() == null) continue;
            validateAffiliationTypeMatchesRole(userId, affiliation);
            if (affiliationRepository.existsCurrentVerifiedAffiliationById(
                    affiliation.getId(), userId, DIU_INSTITUTION_CODE, AffiliationVerificationStatus.VERIFIED)) {
                return affiliation;
            }
        }
        throw new AccessDeniedException("A current Admin-verified DIU Student or Faculty affiliation is required.");
    }

    private void validateAffiliationTypeMatchesRole(UUID userId, Affiliation affiliation) {
        boolean matches = (affiliation.getAffiliationType() == AffiliationType.STUDENT
                && userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT"))
                || (affiliation.getAffiliationType() == AffiliationType.FACULTY
                && userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY"));
        if (!matches) throw new AccessDeniedException("The verified affiliation type does not match the researcher's account role.");
    }

    private ResearchProjectInvitationPageResponse toPageResponse(Page<ResearchProjectInvitation> page) {
        List<UUID> ids = page.getContent().stream()
                .flatMap(item -> java.util.stream.Stream.of(item.getInviter().getId(), item.getInvitee().getId()))
                .distinct().toList();
        Map<UUID, ResearcherProfile> profiles = profileMap(ids);
        List<ResearchProjectInvitationResponse> content = page.getContent().stream()
                .map(item -> toResponse(item, profiles)).toList();
        return new ResearchProjectInvitationPageResponse(content, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages(), page.isFirst(), page.isLast());
    }

    private ResearchProjectInvitationResponse toResponse(
            ResearchProjectInvitation invitation, Map<UUID, ResearcherProfile> profiles) {
        Affiliation affiliation = invitation.getInviteeAffiliation();
        return new ResearchProjectInvitationResponse(
                invitation.getId(), invitation.getProject().getId(), invitation.getProject().getTitle(),
                invitation.getStatus(), invitation.getInvitationMessage(), invitation.getSentAt(), invitation.getRespondedAt(),
                invitation.getInviter().getId(), invitation.getInviter().getUsername(), displayName(profiles, invitation.getInviter().getId()),
                invitation.getInvitee().getId(), invitation.getInvitee().getUsername(), displayName(profiles, invitation.getInvitee().getId()),
                affiliation.getDepartmentName(), affiliation.getProgramName(), affiliation.getAffiliationType(), invitation.getVersion());
    }

    private ResearchProjectMemberResponse toMemberResponse(
            ResearchProjectMember member, Map<UUID, ResearcherProfile> profiles) {
        Affiliation affiliation = member.getMemberAffiliation();
        return new ResearchProjectMemberResponse(
                member.getId(), member.getProject().getId(), member.getMember().getId(),
                member.getMember().getUsername(), displayName(profiles, member.getMember().getId()),
                affiliation.getAffiliationType(), affiliation.getDepartmentName(), affiliation.getProgramName(),
                member.getStatus(), member.getJoinedAt(), member.getRemovedAt(), member.getVersion(),
                member.getOpportunityRole() == null ? null : member.getOpportunityRole().getRoleName(),
                member.getTaskReviewRole(), avatarUrl(profiles, member.getMember().getId()));
    }

    private Map<UUID, ResearcherProfile> profileMap(List<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) return Map.of();
        Map<UUID, ResearcherProfile> profiles = new HashMap<>();
        for (ResearcherProfile profile : profileRepository.findAllByUserIdIn(userIds)) {
            profiles.put(profile.getUserId(), profile);
        }
        return profiles;
    }

    private String avatarUrl(Map<UUID, ResearcherProfile> profiles, UUID userId) {
        ResearcherProfile profile = profiles.get(userId);
        return profile == null ? null : profile.getAvatarUrl();
    }

    private String displayName(Map<UUID, ResearcherProfile> profiles, UUID userId) {
        ResearcherProfile profile = profiles.get(userId);
        return profile == null ? null : profile.getDisplayName();
    }

    private String normalizeOptionalMessage(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim();
        if (normalized.length() > 1500) throw badRequest("Invitation message must not exceed 1500 characters.");
        return normalized;
    }

    private PageRequest pageable(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest("Page must be non-negative and size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("sentAt"), Sort.Order.desc("id")));
    }

    private ResponseStatusException projectNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Research project not found.");
    }
    private ResponseStatusException invitationNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Project invitation not found.");
    }
    private ResponseStatusException memberNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Active Project member not found.");
    }
    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
