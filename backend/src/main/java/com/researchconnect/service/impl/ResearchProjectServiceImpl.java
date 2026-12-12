
package com.researchconnect.service.impl;

import com.researchconnect.dto.ProjectMilestoneCreateRequest;
import com.researchconnect.dto.ProjectMilestoneResponse;
import com.researchconnect.dto.ProjectMilestoneUpdateRequest;
import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectPageResponse;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectSummaryResponse;
import com.researchconnect.dto.ResearchProjectUpdateRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearchProjectMilestone;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.ProjectMilestoneStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.OpportunityInvitationRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.ResearchProjectMilestoneRepository;
import com.researchconnect.repository.ResearchProjectRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.service.ResearchProjectService;
import com.researchconnect.service.InAppNotificationService;
import com.researchconnect.service.ResearchProjectInvitationService;
import com.researchconnect.service.ResearchProjectCollaborationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ResearchProjectServiceImpl implements ResearchProjectService {

    private static final String DIU_INSTITUTION_CODE = "DIU";

    private static final int MAX_PAGE_SIZE = 100;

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
    private ResearchProjectMilestoneRepository milestoneRepository;

    @Autowired
    private OpportunityInvitationRepository opportunityInvitationRepository;

    @Autowired
    private OpportunityApplicationRepository opportunityApplicationRepository;

    @Autowired
    private ResearchProjectMemberRepository projectMemberRepository;

    @Autowired
    private ResearchProjectInvitationService projectInvitationService;

    @Autowired
    private ResearchProjectCollaborationService projectCollaborationService;

    @Autowired
    private InAppNotificationService inAppNotificationService;


    // =====================================================
    // CREATE PROJECT
    // =====================================================

    @Override
    @Transactional
    public ResearchProjectResponse createProject(
            UUID authenticatedUserId,
            ResearchProjectCreateRequest request
    ) {

        CreatorContext creator =
                requireEligibleCreatorForWrite(
                        authenticatedUserId,
                        request.affiliationId()
                );

        ResearchOpportunity sourceOpportunity = null;

        if (request.sourceOpportunityId() != null) {

            sourceOpportunity =
                    researchOpportunityRepository
                            .findOwnedByIdForUpdate(
                                    request.sourceOpportunityId(),
                                    authenticatedUserId
                            )
                            .orElseThrow(this::projectNotFound);

            if (!sourceOpportunity.getCreatorAffiliation()
                    .getId()
                    .equals(creator.affiliation().getId())) {

                throw badRequest(
                        "The source opportunity must use the selected project affiliation."
                );
            }

            if (sourceOpportunity.getResearchProject() != null) {
                throw conflict(
                        "An Opportunity already linked to a Project cannot be converted into a second Project."
                );
            }

            boolean alreadyConverted =
                    researchProjectRepository
                            .existsBySourceOpportunity_Id(
                                    request.sourceOpportunityId()
                            );

            if (alreadyConverted) {
                throw conflict(
                        "A project has already been created from this opportunity."
                );
            }
        }

        validateTargetDates(
                request.targetStartDate(),
                request.targetEndDate()
        );

        ResearchProject project = new ResearchProject();

        project.setOwner(creator.user());
        project.setOwnerAffiliation(creator.affiliation());
        project.setSourceOpportunity(sourceOpportunity);

        project.setTitle(
                normalizeRequiredText(
                        request.title(),
                        "Project title",
                        5,
                        180
                )
        );

        project.setResearchGoal(
                normalizeOptionalText(
                        request.researchGoal(),
                        "Research goal",
                        1,
                        5000
                )
        );

        project.setResearchArea(
                normalizeOptionalText(
                        request.researchArea(),
                        "Research area",
                        2,
                        150
                )
        );

        project.setProjectStage(
                request.projectStage() == null
                        ? ResearchProjectStage.IDEA
                        : request.projectStage()
        );

        project.setStatus(ResearchProjectStatus.DRAFT);

        project.setTargetStartDate(request.targetStartDate());
        project.setTargetEndDate(request.targetEndDate());

        ResearchProject saved =
                researchProjectRepository.saveAndFlush(project);

        // Recruitment-first conversion and Project-first recruitment converge
        // on the same relationship. The originating Opportunity becomes the
        // Project's first linked campaign, so lifecycle and exclusivity rules
        // apply consistently in either entry path.
        if (sourceOpportunity != null) {
            saved.addRecruitmentOpportunity(sourceOpportunity);
            researchOpportunityRepository.saveAndFlush(sourceOpportunity);

            // If this Opportunity was recruited before it was converted into
            // a Project, bring its already-accepted role invitees into the
            // newly created workspace as members too.
            List<OpportunityInvitation> acceptedInvitations = opportunityInvitationRepository
                    .findAllByOpportunity_IdAndStatus(
                            sourceOpportunity.getId(), OpportunityInvitationStatus.ACCEPTED
                    );
            for (OpportunityInvitation invitation : acceptedInvitations) {
                if (projectMemberRepository.existsByProject_IdAndMember_IdAndStatusIn(
                        saved.getId(), invitation.getInvitee().getId(),
                        List.of(ResearchProjectMembershipStatus.ACTIVE,
                                ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH)
                )) {
                    continue;
                }
                ResearchProjectMember member = new ResearchProjectMember();
                member.setProject(saved);
                member.setMember(invitation.getInvitee());
                member.setMemberAffiliation(invitation.getInviteeAffiliation());
                member.setOpportunity(sourceOpportunity);
                member.setOpportunityRole(invitation.getOpportunityRole());
                member.setOpportunityInvitation(invitation);
                member.setStatus(ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH);
                member.setJoinedAt(invitation.getRespondedAt() == null ? Instant.now() : invitation.getRespondedAt());
                projectMemberRepository.save(member);
            }

            // Applicants accepted before a recruitment-first Opportunity is
            // converted into a Project receive the same limited preview access.
            List<OpportunityApplication> acceptedApplications = opportunityApplicationRepository
                    .findAllByOpportunity_IdAndStatus(
                            sourceOpportunity.getId(), OpportunityApplicationStatus.ACCEPTED
                    );
            for (OpportunityApplication application : acceptedApplications) {
                if (projectMemberRepository.existsByProject_IdAndMember_IdAndStatusIn(
                        saved.getId(), application.getApplicant().getId(),
                        List.of(ResearchProjectMembershipStatus.ACTIVE,
                                ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH)
                )) {
                    continue;
                }
                ResearchProjectMember member = new ResearchProjectMember();
                member.setProject(saved);
                member.setMember(application.getApplicant());
                member.setMemberAffiliation(application.getApplicantAffiliation());
                member.setOpportunity(sourceOpportunity);
                member.setOpportunityRole(application.getOpportunityRole());
                member.setApplication(application);
                member.setStatus(ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH);
                member.setJoinedAt(application.getReviewedAt() == null ? Instant.now() : application.getReviewedAt());
                projectMemberRepository.save(member);
            }
            projectMemberRepository.flush();
        }

        return toProjectResponse(saved);
    }


    // =====================================================
    // LIST MY PROJECTS
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectPageResponse listMyProjects(
            UUID authenticatedUserId,
            ResearchProjectStatus status,
            String query,
            int page,
            int size
    ) {

        requireEligibleResearcherForRead(authenticatedUserId);

        if (page < 0) {
            throw badRequest("Page index cannot be negative.");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest(
                    "Page size must be between 1 and "
                            + MAX_PAGE_SIZE + "."
            );
        }

        String normalizedQuery =
                query == null
                        ? ""
                        : query.trim();

        if (normalizedQuery.length() > 180) {
            throw badRequest("Search query is too long.");
        }

        PageRequest pageable =
                PageRequest.of(
                        page,
                        size,
                        Sort.by(Sort.Direction.DESC, "updatedAt")
                );

        Page<ResearchProject> result =
                researchProjectRepository.findOwnedProjects(
                        authenticatedUserId,
                        status,
                        normalizedQuery,
                        pageable
                );

        List<ResearchProjectSummaryResponse> content =
                result.getContent()
                        .stream()
                        .map(this::toSummaryResponse)
                        .toList();

        return new ResearchProjectPageResponse(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }


    // =====================================================
    // GET MY PROJECT
    // =====================================================

    @Override
    @Transactional(readOnly = true)
    public ResearchProjectResponse getMyProject(
            UUID authenticatedUserId,
            UUID projectId
    ) {

        requireEligibleResearcherForRead(authenticatedUserId);

        ResearchProject project =
                researchProjectRepository
                        .findReadableById(
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::projectNotFound);

        return toProjectResponse(project);
    }


    @Override
    @Transactional(readOnly = true)
    public ResearchProjectPageResponse listSharedProjects(
            UUID authenticatedUserId,
            ResearchProjectStatus status,
            String query,
            int page,
            int size
    ) {
        requireEligibleResearcherForRead(authenticatedUserId);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest("Page index must be non-negative and size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
        String normalizedQuery = query == null ? "" : query.trim();
        if (normalizedQuery.length() > 180) throw badRequest("Search query is too long.");
        Page<ResearchProject> result = researchProjectRepository.findSharedProjects(
                authenticatedUserId,
                status,
                normalizedQuery,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"))
        );
        List<ResearchProject> pageProjects = result.getContent();
        Map<UUID, ResearchProjectMembershipStatus> membershipStatuses = pageProjects.isEmpty()
                ? Map.of()
                : projectMemberRepository.findByProject_IdInAndMember_IdAndStatusIn(
                        pageProjects.stream().map(ResearchProject::getId).toList(),
                        authenticatedUserId,
                        List.of(ResearchProjectMembershipStatus.ACTIVE,
                                ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH)
                ).stream().collect(Collectors.toMap(
                        member -> member.getProject().getId(),
                        ResearchProjectMember::getStatus,
                        (first, second) -> first
                ));
        List<ResearchProjectSummaryResponse> content = pageProjects.stream()
                .map(project -> toSummaryResponse(project, membershipStatuses.get(project.getId())))
                .toList();
        return new ResearchProjectPageResponse(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isFirst(), result.isLast());
    }


    // =====================================================
    // UPDATE PROJECT DETAILS
    // =====================================================

    @Override
    @Transactional
    public ResearchProjectResponse updateProject(
            UUID authenticatedUserId,
            UUID projectId,
            ResearchProjectUpdateRequest request
    ) {

        requireEligibleResearcherForWrite(authenticatedUserId);

        ResearchProject project =
                researchProjectRepository
                        .findOwnedByIdForUpdate(
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::projectNotFound);

        checkExpectedVersion(
                project.getVersion(),
                request.expectedVersion()
        );

        if (project.getStatus() == ResearchProjectStatus.CANCELLED
                || project.getStatus() == ResearchProjectStatus.ARCHIVED) {

            throw conflict(
                    "Cancelled or archived projects cannot be edited."
            );
        }

        validateTargetDates(
                request.targetStartDate(),
                request.targetEndDate()
        );

        project.setTitle(
                normalizeRequiredText(
                        request.title(),
                        "Project title",
                        5,
                        180
                )
        );

        project.setResearchGoal(
                normalizeOptionalText(
                        request.researchGoal(),
                        "Research goal",
                        1,
                        5000
                )
        );

        project.setResearchArea(
                normalizeOptionalText(
                        request.researchArea(),
                        "Research area",
                        2,
                        150
                )
        );

        if (request.projectStage() == null) {
            throw badRequest("Project stage is required.");
        }

        project.setProjectStage(request.projectStage());
        project.setTargetStartDate(request.targetStartDate());
        project.setTargetEndDate(request.targetEndDate());

        ResearchProject saved =
                researchProjectRepository.saveAndFlush(project);

        return toProjectResponse(saved);
    }


    // =====================================================
    // UPDATE PROJECT LIFECYCLE STATUS
    // =====================================================

    @Override
    @Transactional
    public ResearchProjectResponse updateProjectStatus(
            UUID authenticatedUserId,
            UUID projectId,
            ResearchProjectStatusUpdateRequest request
    ) {

        requireEligibleResearcherForWrite(authenticatedUserId);

        ResearchProject project =
                researchProjectRepository
                        .findOwnedByIdForUpdate(
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::projectNotFound);

        checkExpectedVersion(
                project.getVersion(),
                request.expectedVersion()
        );

        ResearchProjectStatus currentStatus = project.getStatus();
        ResearchProjectStatus targetStatus = request.status();

        if (targetStatus == null) {
            throw badRequest("Target project status is required.");
        }

        if (!isAllowedProjectTransition(
                currentStatus,
                targetStatus
        )) {
            throw conflict(
                    "Project status cannot change from "
                            + currentStatus + " to " + targetStatus + "."
            );
        }

        Instant now = Instant.now();

        if (targetStatus == ResearchProjectStatus.ACTIVE
                && project.getActivatedAt() == null) {
            project.setActivatedAt(now);
        }

        if (targetStatus == ResearchProjectStatus.COMPLETED) {
            project.setCompletedAt(now);
        }

        if (targetStatus == ResearchProjectStatus.CANCELLED) {
            project.setCancelledAt(now);
        }

        if (targetStatus == ResearchProjectStatus.ARCHIVED) {
            project.setArchivedAt(now);
        }

        project.setStatus(targetStatus);

        if (targetStatus == ResearchProjectStatus.ACTIVE) {
            List<ResearchProjectMember> waitingMembers =
                    projectMemberRepository.findWaitingForPublishByProjectIdForUpdate(projectId);
            waitingMembers.forEach(member -> member.setStatus(ResearchProjectMembershipStatus.ACTIVE));
            if (!waitingMembers.isEmpty()) {
                projectMemberRepository.saveAllAndFlush(waitingMembers);
            }
        }

        // Recruitment campaigns follow the Project lifecycle. A held Project
        // pauses open recruitment; a terminal Project cancels every draft or
        // active campaign. Returning a Project to ACTIVE never silently
        // republishes a previously paused campaign.
        if (targetStatus == ResearchProjectStatus.ON_HOLD) {
            List<ResearchOpportunity> openCampaigns =
                    researchOpportunityRepository.findAllByResearchProject_IdAndStatusIn(
                            projectId,
                            List.of(com.researchconnect.enums.OpportunityStatus.OPEN)
                    );
            openCampaigns.forEach(campaign ->
                    campaign.setStatus(com.researchconnect.enums.OpportunityStatus.PAUSED)
            );
            researchOpportunityRepository.saveAllAndFlush(openCampaigns);
        } else if (targetStatus == ResearchProjectStatus.COMPLETED
                || targetStatus == ResearchProjectStatus.CANCELLED
                || targetStatus == ResearchProjectStatus.ARCHIVED) {
            List<ResearchOpportunity> campaigns =
                    researchOpportunityRepository.findAllByResearchProject_IdAndStatusIn(
                            projectId,
                            List.of(
                                    com.researchconnect.enums.OpportunityStatus.DRAFT,
                                    com.researchconnect.enums.OpportunityStatus.OPEN,
                                    com.researchconnect.enums.OpportunityStatus.PAUSED
                            )
                    );
            campaigns.forEach(campaign ->
                    campaign.setStatus(com.researchconnect.enums.OpportunityStatus.CANCELLED)
            );
            researchOpportunityRepository.saveAllAndFlush(campaigns);
        }

        if (targetStatus == ResearchProjectStatus.COMPLETED
                || targetStatus == ResearchProjectStatus.CANCELLED
                || targetStatus == ResearchProjectStatus.ARCHIVED) {
            projectInvitationService.cancelPendingInvitationsForProject(projectId);
            projectCollaborationService.closeOpenWorkForTerminalProject(authenticatedUserId, projectId);
        }

        ResearchProject saved =
                researchProjectRepository.saveAndFlush(project);

        return toProjectResponse(saved);
    }


    // =====================================================
    // CREATE MILESTONE
    // =====================================================

    @Override
    @Transactional
    public ProjectMilestoneResponse createMilestone(
            UUID authenticatedUserId,
            UUID projectId,
            ProjectMilestoneCreateRequest request
    ) {

        requireEligibleResearcherForWrite(authenticatedUserId);

        ResearchProject project =
                researchProjectRepository
                        .findOwnedByIdForUpdate(
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::projectNotFound);

        ensureMilestonesEditable(project);

        ResearchProjectMilestone milestone =
                new ResearchProjectMilestone();

        milestone.setTitle(
                normalizeRequiredText(
                        request.title(),
                        "Milestone title",
                        3,
                        180
                )
        );

        milestone.setDescription(
                normalizeOptionalText(
                        request.description(),
                        "Milestone description",
                        1,
                        2000
                )
        );

        milestone.setDueDate(request.dueDate());
        milestone.setStatus(ProjectMilestoneStatus.PLANNED);
        milestone.setCompletedAt(null);
        milestone.setDisplayOrder(request.displayOrder());

        project.addMilestone(milestone);

        ResearchProjectMilestone savedMilestone =
                milestoneRepository.saveAndFlush(milestone);
        notifyActiveProjectMembers(project, authenticatedUserId, "PROJECT_MILESTONE_CREATED",
                "New project milestone", "A new milestone was added: " + savedMilestone.getTitle() + ".",
                savedMilestone.getId());

        return toMilestoneResponse(savedMilestone);
    }


    // =====================================================
    // UPDATE MILESTONE
    // =====================================================

    @Override
    @Transactional
    public ProjectMilestoneResponse updateMilestone(
            UUID authenticatedUserId,
            UUID projectId,
            UUID milestoneId,
            ProjectMilestoneUpdateRequest request
    ) {

        requireEligibleResearcherForWrite(authenticatedUserId);

        ResearchProject project =
                researchProjectRepository
                        .findOwnedByIdForUpdate(
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::projectNotFound);

        ensureMilestonesEditable(project);

        ResearchProjectMilestone milestone =
                milestoneRepository
                        .findOwnedMilestoneForUpdate(
                                milestoneId,
                                projectId,
                                authenticatedUserId
                        )
                        .orElseThrow(this::milestoneNotFound);

        checkExpectedVersion(
                milestone.getVersion(),
                request.expectedVersion()
        );

        milestone.setTitle(
                normalizeRequiredText(
                        request.title(),
                        "Milestone title",
                        3,
                        180
                )
        );

        milestone.setDescription(
                normalizeOptionalText(
                        request.description(),
                        "Milestone description",
                        1,
                        2000
                )
        );

        milestone.setDueDate(request.dueDate());
        milestone.setDisplayOrder(request.displayOrder());

        if (request.status() == null) {
            throw badRequest("Milestone status is required.");
        }

        milestone.setStatus(request.status());

        if (request.status() == ProjectMilestoneStatus.COMPLETED) {

            if (milestone.getCompletedAt() == null) {
                milestone.setCompletedAt(Instant.now());
            }

        } else {
            milestone.setCompletedAt(null);
        }

        ResearchProjectMilestone saved =
                milestoneRepository.saveAndFlush(milestone);
        notifyActiveProjectMembers(project, authenticatedUserId, "PROJECT_MILESTONE_UPDATED",
                "Project milestone updated", "The milestone was updated: " + saved.getTitle() + ".",
                saved.getId());

        return toMilestoneResponse(saved);
    }


    private void notifyActiveProjectMembers(
            ResearchProject project, UUID actorUserId, String type,
            String title, String body, UUID milestoneId
    ) {
        for (ResearchProjectMember member : projectMemberRepository.findActiveMembersByProjectId(project.getId())) {
            if (!member.getMember().getId().equals(actorUserId)) {
                inAppNotificationService.createNotification(
                        member.getMember(), project.getOwner(), type, title, body,
                        "MILESTONE", milestoneId
                );
            }
        }
    }

    // =====================================================
    // ACCOUNT AND ROLE AUTHORIZATION
    // =====================================================

    private CreatorContext requireEligibleCreatorForWrite(
            UUID userId,
            UUID affiliationId
    ) {

        User user = requireEligibleResearcherForWrite(userId);

        Affiliation affiliation =
                affiliationRepository
                        .findCurrentOwnedByIdForUpdate(
                                affiliationId,
                                userId
                        )
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "A current owned DIU affiliation is required."
                                )
                        );

        validateAffiliationEligibility(userId, affiliation);

        return new CreatorContext(user, affiliation);
    }


    private User requireEligibleResearcherForWrite(UUID userId) {

        User user =
                userRepository
                        .findByIdAndAccountStatusForUpdate(
                                userId,
                                AccountStatus.ACTIVE
                        )
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "An active Student or Faculty account is required."
                                )
                        );

        validateResearcherRole(userId);

        return user;
    }


    private void requireEligibleResearcherForRead(UUID userId) {

        User user =
                userRepository.findById(userId)
                        .orElseThrow(
                                () -> new AccessDeniedException(
                                        "An active Student or Faculty account is required."
                                )
                        );

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "An active Student or Faculty account is required."
            );
        }

        validateResearcherRole(userId);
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
                    "Administrator accounts cannot manage research projects."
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
                    "Only Student and Faculty accounts can manage research projects."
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
                    "Only DIU affiliations can be used for research projects."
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

        boolean roleMatchesAffiliation =
                (
                        affiliation.getAffiliationType()
                                == AffiliationType.STUDENT
                                && hasStudentRole
                )
                        ||
                        (
                                affiliation.getAffiliationType()
                                        == AffiliationType.FACULTY
                                        && hasFacultyRole
                        );

        if (!roleMatchesAffiliation) {
            throw new AccessDeniedException(
                    "The selected affiliation does not match the account role."
            );
        }
    }


    // =====================================================
    // PROJECT LIFECYCLE RULES
    // =====================================================

    private boolean isAllowedProjectTransition(
            ResearchProjectStatus current,
            ResearchProjectStatus target
    ) {

        return switch (current) {

            case DRAFT ->
                    target == ResearchProjectStatus.ACTIVE
                            || target == ResearchProjectStatus.CANCELLED;

            case ACTIVE ->
                    target == ResearchProjectStatus.ON_HOLD
                            || target == ResearchProjectStatus.COMPLETED
                            || target == ResearchProjectStatus.CANCELLED;

            case ON_HOLD ->
                    target == ResearchProjectStatus.ACTIVE
                            || target == ResearchProjectStatus.COMPLETED
                            || target == ResearchProjectStatus.CANCELLED;

            case COMPLETED, CANCELLED ->
                    target == ResearchProjectStatus.ARCHIVED;

            case ARCHIVED -> false;
        };
    }


    private void ensureMilestonesEditable(ResearchProject project) {

        ResearchProjectStatus status = project.getStatus();

        if (status == ResearchProjectStatus.COMPLETED
                || status == ResearchProjectStatus.CANCELLED
                || status == ResearchProjectStatus.ARCHIVED) {

            throw conflict(
                    "Milestones cannot be changed for a completed, cancelled or archived project."
            );
        }
    }


    // =====================================================
    // VALIDATION HELPERS
    // =====================================================

    private void validateTargetDates(
            java.time.LocalDate startDate,
            java.time.LocalDate endDate
    ) {

        if (startDate != null
                && endDate != null
                && endDate.isBefore(startDate)) {

            throw badRequest(
                    "Target end date cannot be before target start date."
            );
        }
    }


    private String normalizeRequiredText(
            String value,
            String fieldName,
            int minLength,
            int maxLength
    ) {

        if (value == null || value.isBlank()) {
            throw badRequest(fieldName + " is required.");
        }

        String normalized = value.trim();

        if (normalized.length() < minLength
                || normalized.length() > maxLength) {

            throw badRequest(
                    fieldName + " must contain between "
                            + minLength + " and " + maxLength + " characters."
            );
        }

        return normalized;
    }


    private String normalizeOptionalText(
            String value,
            String fieldName,
            int minLength,
            int maxLength
    ) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.trim();

        if (normalized.length() < minLength
                || normalized.length() > maxLength) {

            throw badRequest(
                    fieldName + " must contain between "
                            + minLength + " and " + maxLength + " characters."
            );
        }

        return normalized;
    }


    private void checkExpectedVersion(
            long actualVersion,
            Long expectedVersion
    ) {

        if (expectedVersion == null) {
            throw badRequest("Expected version is required.");
        }

        if (actualVersion != expectedVersion) {
            throw conflict(
                    "This resource has changed. Refresh it and try again."
            );
        }
    }


    // =====================================================
    // RESPONSE MAPPERS
    // =====================================================

    private ResearchProjectSummaryResponse toSummaryResponse(ResearchProject project) {
        return toSummaryResponse(project, null);
    }

    private ResearchProjectSummaryResponse toSummaryResponse(
            ResearchProject project, ResearchProjectMembershipStatus membershipStatus
    ) {

        ResearchOpportunity source = project.getSourceOpportunity();

        return new ResearchProjectSummaryResponse(
                project.getId(),
                project.getTitle(),
                project.getResearchArea(),
                project.getProjectStage(),
                project.getStatus(),
                project.getTargetStartDate(),
                project.getTargetEndDate(),
                source == null ? null : source.getId(),
                source == null ? null : source.getTitle(),
                project.getVersion(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                membershipStatus
        );
    }


    private ResearchProjectResponse toProjectResponse(
            ResearchProject project
    ) {

        Affiliation affiliation = project.getOwnerAffiliation();

        ResearchOpportunity source = project.getSourceOpportunity();

        List<ProjectMilestoneResponse> milestones =
                project.getMilestones()
                        .stream()
                        .map(this::toMilestoneResponse)
                        .toList();

        return new ResearchProjectResponse(
                project.getId(),
                project.getOwner().getId(),
                affiliation.getId(),
                affiliation.getAffiliationType(),
                affiliation.getInstitutionCode(),
                affiliation.getInstitutionName(),
                affiliation.getDepartmentName(),
                affiliation.getProgramName(),
                source == null ? null : source.getId(),
                source == null ? null : source.getTitle(),
                project.getTitle(),
                project.getResearchGoal(),
                project.getResearchArea(),
                project.getProjectStage(),
                project.getStatus(),
                project.getTargetStartDate(),
                project.getTargetEndDate(),
                project.getActivatedAt(),
                project.getCompletedAt(),
                project.getCancelledAt(),
                project.getArchivedAt(),
                milestones,
                project.getRecruitmentOpportunities()
                        .stream()
                        .map(opportunity -> new com.researchconnect.dto.ResearchProjectRecruitmentOpportunityResponse(
                                opportunity.getId(),
                                opportunity.getTitle(),
                                opportunity.getStatus(),
                                opportunity.getVisibility(),
                                opportunity.getPublishedAt(),
                                opportunity.getApplicationDeadlineAt(),
                                opportunity.getVersion()
                        ))
                        .toList(),
                project.getVersion(),
                project.getCreatedAt(),
                project.getUpdatedAt()
        );
    }


    private ProjectMilestoneResponse toMilestoneResponse(
            ResearchProjectMilestone milestone
    ) {

        return new ProjectMilestoneResponse(
                milestone.getId(),
                milestone.getProject().getId(),
                milestone.getTitle(),
                milestone.getDescription(),
                milestone.getDueDate(),
                milestone.getStatus(),
                milestone.getCompletedAt(),
                milestone.getDisplayOrder(),
                milestone.getVersion(),
                milestone.getCreatedAt(),
                milestone.getUpdatedAt()
        );
    }


    // =====================================================
    // EXCEPTIONS
    // =====================================================

    private ResponseStatusException projectNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Research project not found."
        );
    }


    private ResponseStatusException milestoneNotFound() {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Project milestone not found."
        );
    }


    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }


    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                message
        );
    }


    private record CreatorContext(
            User user,
            Affiliation affiliation
    ) {
    }
}
