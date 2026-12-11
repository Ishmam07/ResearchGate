package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.AdminCollaborationRequestAuditHistoryResponse;
import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.dto.ResearchProjectInvitationDecisionRequest;
import com.researchconnect.dto.ResearchProjectInvitationResponse;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectUpdateRequest;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.entity.VerificationRecord;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.enums.ResearchProjectMembershipStatus;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.enums.CollaborationRequestAuditRequestType;
import com.researchconnect.repository.ResearchProjectInvitationRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.service.ResearchProjectInvitationService;
import com.researchconnect.service.AdminCollaborationRequestAuditService;
import com.researchconnect.service.ResearchProjectService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResearchProjectInvitationServiceIntegrationTest {

    private static final String DIU_CODE = "DIU";
    private static final String ADMIN_ID_CARD_REVIEW = "ADMIN_ID_CARD_REVIEW";

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ResearchProjectService projectService;

    @Autowired
    private ResearchProjectInvitationService invitationService;

    @Autowired
    private ResearchProjectInvitationRepository invitationRepository;

    @Autowired
    private AdminCollaborationRequestAuditService collaborationAuditService;

    @Autowired
    private ResearchProjectMemberRepository memberRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();
        assertEquals("researchconnect_test", databaseName,
                "Project invitation integration tests must never use a non-test database.");
    }

    @Test
    void ownerCanInviteAndAcceptedInvitationCreatesMemberWithReadOnlyProjectAccess() {
        Fixture fixture = createFixture(ProfileVisibility.CAMPUS);
        activateProject(fixture);

        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), "Join the NLP evaluation workstream.")
        );
        assertEquals(ResearchProjectInvitationStatus.PENDING, sent.status());
        assertEquals(1, invitationService.getMyInvitations(
                fixture.invitee().getId(), ResearchProjectInvitationStatus.PENDING, 0, 20
        ).totalElements());
        assertFalse(memberRepository.existsByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));

        ResearchProjectInvitationResponse accepted = invitationService.decideInvitation(
                fixture.invitee().getId(), sent.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED)
        );
        assertEquals(ResearchProjectInvitationStatus.ACCEPTED, accepted.status());
        assertTrue(memberRepository.existsByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));

        List<Map<String, Object>> auditRows = loadAuditRows(
                "research_project_invitation_id", sent.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("PENDING", auditRows.get(0).get("to_status"));
        assertEquals(fixture.owner().getId(), auditRows.get(0).get("actor_user_id"));
        assertEquals("PENDING", auditRows.get(1).get("from_status"));
        assertEquals("ACCEPTED", auditRows.get(1).get("to_status"));
        assertEquals(fixture.invitee().getId(), auditRows.get(1).get("actor_user_id"));

        ResearchProjectResponse sharedProject = projectService.getMyProject(
                fixture.invitee().getId(), fixture.projectId()
        );
        assertEquals(fixture.projectId(), sharedProject.id());
        assertEquals(1, projectService.listSharedProjects(
                fixture.invitee().getId(), null, null, 0, 20
        ).totalElements());

        assertThrows(ResponseStatusException.class, () -> projectService.updateProject(
                fixture.invitee().getId(), fixture.projectId(),
                new ResearchProjectUpdateRequest(
                        "A member cannot edit this project", "Research goal", "NLP",
                        ResearchProjectStage.PLANNING,
                        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31), sharedProject.version()
                )
        ));
    }

    @Test
    void acceptedDirectInvitationToDraftProjectAppearsAsPreviewUntilActivation() {
        Fixture fixture = createFixture(ProfileVisibility.CAMPUS);
        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null));

        ResearchProjectInvitationResponse accepted = invitationService.decideInvitation(
                fixture.invitee().getId(), sent.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED));

        assertEquals(ResearchProjectInvitationStatus.ACCEPTED, accepted.status());
        assertEquals(1, memberRepository.countByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.WAITING_FOR_PUBLISH));
        assertEquals(1, projectService.listSharedProjects(
                fixture.invitee().getId(), null, null, 0, 20).totalElements());
        assertThrows(ResponseStatusException.class, () ->
                projectService.getMyProject(fixture.invitee().getId(), fixture.projectId()));

        activateProject(fixture);
        assertTrue(memberRepository.existsByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE));
        assertEquals(fixture.projectId(), projectService.getMyProject(
                fixture.invitee().getId(), fixture.projectId()).id());
    }

    @Test
    void activeAdminCanSearchCollaborationRequestAuditWithoutChangingAppendOnlyHistory() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);

        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(),
                fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(
                        fixture.invitee().getId(),
                        "Please join the Bangla speech evaluation workstream."
                )
        );
        invitationService.decideInvitation(
                fixture.invitee().getId(),
                sent.id(),
                new ResearchProjectInvitationDecisionRequest(
                        ResearchProjectInvitationStatus.ACCEPTED
                )
        );
        entityManager.flush();

        // An ordinary active Student must not read the privileged audit feed.
        assertThrows(ResponseStatusException.class, () ->
                collaborationAuditService.searchAuditHistory(
                        fixture.invitee().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(), null, null, null, null, 0, 20
                )
        );

        // Promote the test owner to an active Admin for the privileged read.
        Role adminRole = entityManager.find(Role.class, "ADMIN");
        UserRole adminAssignment = new UserRole();
        adminAssignment.setId(new UserRoleId(fixture.owner().getId(), "ADMIN"));
        adminAssignment.setUser(fixture.owner());
        adminAssignment.setRole(adminRole);
        entityManager.persist(adminAssignment);
        entityManager.flush();

        AdminCollaborationRequestAuditHistoryResponse actorFiltered =
                collaborationAuditService.searchAuditHistory(
                        fixture.owner().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(),
                        fixture.owner().getId(),
                        fixture.owner().getUsername().substring(0, 4),
                        null,
                        null,
                        0,
                        20
                );

        assertEquals(1, actorFiltered.totalElements());
        assertEquals(1, actorFiltered.items().size());
        assertEquals("PENDING", actorFiltered.items().get(0).toStatus());
        assertNull(actorFiltered.items().get(0).fromStatus());
        assertEquals(fixture.owner().getId(), actorFiltered.items().get(0).actorUserId());
        assertEquals(fixture.owner().getUsername(), actorFiltered.items().get(0).actorUsername());

        AdminCollaborationRequestAuditHistoryResponse timeFiltered =
                collaborationAuditService.searchAuditHistory(
                        fixture.owner().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(), null, null,
                        Instant.now().minusSeconds(120),
                        Instant.now().plusSeconds(120),
                        0, 20
                );
        assertEquals(2, timeFiltered.totalElements());
        assertThrows(ResponseStatusException.class, () ->
                collaborationAuditService.searchAuditHistory(
                        fixture.owner().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(), null, null,
                        Instant.now().plusSeconds(120),
                        Instant.now().minusSeconds(120),
                        0, 20
                )
        );

        AdminCollaborationRequestAuditHistoryResponse firstPage =
                collaborationAuditService.searchAuditHistory(
                        fixture.owner().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(), null, null, null, null, 0, 1
                );
        AdminCollaborationRequestAuditHistoryResponse secondPage =
                collaborationAuditService.searchAuditHistory(
                        fixture.owner().getId(),
                        CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION,
                        sent.id(), null, null, null, null, 1, 1
                );

        assertEquals(2, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());
        assertEquals(1, firstPage.items().size());
        assertEquals(1, secondPage.items().size());
        assertNotEquals(
                firstPage.items().get(0).auditEventId(),
                secondPage.items().get(0).auditEventId()
        );

        // The administrative search is read-only; the two original events remain.
        assertEquals(2, loadAuditRows("research_project_invitation_id", sent.id()).size());
    }

    @Test
    void projectOwnerCanContinueManagingAnExistingProjectAfterAffiliationBecomesHistorical() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        fixture.ownerAffiliation().setCurrent(false);
        entityManager.flush();

        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
        );

        assertEquals(ResearchProjectInvitationStatus.PENDING, sent.status());
        assertEquals(1, invitationRepository.count());
    }

    @Test
    void ownerWithoutCurrentVerifiedAffiliationCannotInviteCampusVisibleProfile() {
        Fixture fixture = createFixture(ProfileVisibility.CAMPUS);
        fixture.ownerAffiliation().setCurrent(false);
        entityManager.flush();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> invitationService.createInvitation(
                        fixture.owner().getId(), fixture.projectId(),
                        new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
                ));
        assertEquals(0, invitationRepository.count());
    }

    @Test
    void administratorRoleCannotUseProjectInvitationsEvenWhenCombinedWithResearcherRole() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        Role adminRole = entityManager.find(Role.class, "ADMIN");
        UserRole additionalAdminRole = new UserRole();
        additionalAdminRole.setId(new UserRoleId(fixture.owner().getId(), "ADMIN"));
        additionalAdminRole.setUser(fixture.owner());
        additionalAdminRole.setRole(adminRole);
        entityManager.persist(additionalAdminRole);
        entityManager.flush();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> invitationService.createInvitation(
                        fixture.owner().getId(), fixture.projectId(),
                        new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
                ));
        assertEquals(0, invitationRepository.count());
    }

    @Test
    void inviteeCannotAcceptAfterTheInvitedAffiliationStopsBeingCurrent() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
        );
        fixture.inviteeAffiliation().setCurrent(false);
        entityManager.flush();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> invitationService.decideInvitation(
                        fixture.invitee().getId(), sent.id(),
                        new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED)
                ));
        assertFalse(memberRepository.existsByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));
        assertEquals(ResearchProjectInvitationStatus.PENDING,
                invitationRepository.findById(sent.id()).orElseThrow().getStatus());
    }

    @Test
    void privateResearcherProfileCannotReceiveDirectProjectInvitation() {
        Fixture fixture = createFixture(ProfileVisibility.PRIVATE);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> invitationService.createInvitation(
                        fixture.owner().getId(), fixture.projectId(),
                        new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
                ));
        assertEquals(0, invitationRepository.count());
    }

    @Test
    void rejectingInvitationDoesNotCreateMembership() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
        );
        ResearchProjectInvitationResponse rejected = invitationService.decideInvitation(
                fixture.invitee().getId(), sent.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.REJECTED)
        );
        assertEquals(ResearchProjectInvitationStatus.REJECTED, rejected.status());
        assertFalse(memberRepository.existsByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.ACTIVE
        ));

        List<Map<String, Object>> auditRows = loadAuditRows(
                "research_project_invitation_id", sent.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("PENDING", auditRows.get(0).get("to_status"));
        assertEquals("PENDING", auditRows.get(1).get("from_status"));
        assertEquals("REJECTED", auditRows.get(1).get("to_status"));
        assertEquals(fixture.invitee().getId(), auditRows.get(1).get("actor_user_id"));
    }

    @Test
    void duplicatePendingInvitationIsRejected() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        invitationService.createInvitation(fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null));
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> invitationService.createInvitation(fixture.owner().getId(), fixture.projectId(),
                        new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), "Duplicate")));
        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void removingMemberRevokesSharedProjectReadAccessAndKeepsHistory() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        activateProject(fixture);
        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
        );
        invitationService.decideInvitation(fixture.invitee().getId(), sent.id(),
                new ResearchProjectInvitationDecisionRequest(ResearchProjectInvitationStatus.ACCEPTED));

        var team = invitationService.getProjectTeam(fixture.owner().getId(), fixture.projectId());
        assertEquals(1, team.members().size());
        var removed = invitationService.removeMember(fixture.owner().getId(), fixture.projectId(), team.members().get(0).id());
        assertEquals(ResearchProjectMembershipStatus.REMOVED, removed.status());
        assertThrows(ResponseStatusException.class,
                () -> projectService.getMyProject(fixture.invitee().getId(), fixture.projectId()));
        assertEquals(0, projectService.listSharedProjects(
                fixture.invitee().getId(), null, null, 0, 20
        ).totalElements());
        assertEquals(1, memberRepository.countByProject_IdAndMember_IdAndStatus(
                fixture.projectId(), fixture.invitee().getId(), ResearchProjectMembershipStatus.REMOVED
        ));
        List<Map<String, Object>> removalAudit = loadAuditRows(
                "research_project_invitation_id", sent.id());
        assertEquals("REMOVED", removalAudit.get(removalAudit.size() - 1).get("to_status"));
    }

    @Test
    void terminalProjectCancelsItsPendingInvitations() {
        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);
        ResearchProjectInvitationResponse sent = invitationService.createInvitation(
                fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectInvitationCreateRequest(fixture.invitee().getId(), null)
        );
        var project = projectService.getMyProject(fixture.owner().getId(), fixture.projectId());
        projectService.updateProjectStatus(fixture.owner().getId(), fixture.projectId(),
                new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.CANCELLED, project.version()));
        assertEquals(ResearchProjectInvitationStatus.CANCELLED,
                invitationRepository.findById(sent.id()).orElseThrow().getStatus());

        List<Map<String, Object>> auditRows = loadAuditRows(
                "research_project_invitation_id", sent.id()
        );
        assertEquals(2, auditRows.size());
        assertNull(auditRows.get(0).get("from_status"));
        assertEquals("PENDING", auditRows.get(0).get("to_status"));
        assertEquals("PENDING", auditRows.get(1).get("from_status"));
        assertEquals("CANCELLED", auditRows.get(1).get("to_status"));
        assertEquals(fixture.owner().getId(), auditRows.get(1).get("actor_user_id"));
    }

    @Test
    void ownerCanListSentInvitationsAcrossProjectsWithFiltersPaginationAndIsolation() {

        Fixture fixture = createFixture(ProfileVisibility.PUBLIC);

        ResearchProjectResponse secondProject = projectService.createProject(
                fixture.owner().getId(),
                new ResearchProjectCreateRequest(
                        fixture.ownerAffiliation().getId(),
                        null,
                        "Second Research Project",
                        "Second project research goal.",
                        "Bangla NLP",
                        ResearchProjectStage.PLANNING,
                        LocalDate.of(2027, 1, 1),
                        LocalDate.of(2027, 12, 31)
                )
        );

        ResearchProjectInvitationResponse pending =
                invitationService.createInvitation(
                        fixture.owner().getId(),
                        fixture.projectId(),
                        new ResearchProjectInvitationCreateRequest(
                                fixture.invitee().getId(),
                                "Pending invitation test."
                        )
                );

        ResearchProjectInvitationResponse accepted =
                invitationService.createInvitation(
                        fixture.owner().getId(),
                        secondProject.id(),
                        new ResearchProjectInvitationCreateRequest(
                                fixture.invitee().getId(),
                                "Accepted invitation test."
                        )
                );

        invitationService.decideInvitation(
                fixture.invitee().getId(),
                accepted.id(),
                new ResearchProjectInvitationDecisionRequest(
                        ResearchProjectInvitationStatus.ACCEPTED
                )
        );

        Fixture anotherOwner = createFixture(ProfileVisibility.PUBLIC);

        ResearchProjectInvitationResponse otherOwnerInvitation =
                invitationService.createInvitation(
                        anotherOwner.owner().getId(),
                        anotherOwner.projectId(),
                        new ResearchProjectInvitationCreateRequest(
                                anotherOwner.invitee().getId(),
                                "Another owner's private invitation."
                        )
                );

        // Owner sees invitations across both of their Projects.
        var all = invitationService.getSentInvitations(
                fixture.owner().getId(), null, 0, 20
        );

        assertEquals(2, all.totalElements());
        assertEquals(2, all.content().size());

        assertTrue(all.content().stream().anyMatch(
                item -> item.id().equals(pending.id())
        ));

        assertTrue(all.content().stream().anyMatch(
                item -> item.id().equals(accepted.id())
        ));

        assertFalse(all.content().stream().anyMatch(
                item -> item.id().equals(otherOwnerInvitation.id())
        ));

        // Status filter: PENDING.
        var pendingOnly = invitationService.getSentInvitations(
                fixture.owner().getId(),
                ResearchProjectInvitationStatus.PENDING,
                0,
                20
        );

        assertEquals(1, pendingOnly.totalElements());
        assertEquals(
                ResearchProjectInvitationStatus.PENDING,
                pendingOnly.content().get(0).status()
        );

        // Status filter: ACCEPTED.
        var acceptedOnly = invitationService.getSentInvitations(
                fixture.owner().getId(),
                ResearchProjectInvitationStatus.ACCEPTED,
                0,
                20
        );

        assertEquals(1, acceptedOnly.totalElements());
        assertEquals(
                ResearchProjectInvitationStatus.ACCEPTED,
                acceptedOnly.content().get(0).status()
        );

        // Pagination.
        var firstPage = invitationService.getSentInvitations(
                fixture.owner().getId(), null, 0, 1
        );

        var secondPage = invitationService.getSentInvitations(
                fixture.owner().getId(), null, 1, 1
        );

        assertEquals(2, firstPage.totalElements());
        assertEquals(2, firstPage.totalPages());
        assertEquals(1, firstPage.content().size());
        assertEquals(1, secondPage.content().size());

        assertNotEquals(
                firstPage.content().get(0).id(),
                secondPage.content().get(0).id()
        );

        // Another owner sees only their own invitation.
        var otherOwnerList = invitationService.getSentInvitations(
                anotherOwner.owner().getId(), null, 0, 20
        );

        assertEquals(1, otherOwnerList.totalElements());
        assertEquals(
                otherOwnerInvitation.id(),
                otherOwnerList.content().get(0).id()
        );
    }

    private List<Map<String, Object>> loadAuditRows(
            String requestColumn,
            UUID requestId
    ) {
        entityManager.flush();
        return jdbcTemplate.queryForList(
                "SELECT from_status, to_status, actor_user_id, note "
                        + "FROM collaboration_request_audit_events "
                        + "WHERE " + requestColumn + " = ? "
                        + "ORDER BY occurred_at ASC, id ASC",
                requestId
        );
    }

    private void activateProject(Fixture fixture) {
        ResearchProjectResponse ownerProject = projectService.getMyProject(
                fixture.owner().getId(), fixture.projectId());
        if (ownerProject.status() == ResearchProjectStatus.DRAFT) {
            projectService.updateProjectStatus(fixture.owner().getId(), fixture.projectId(),
                    new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.ACTIVE, ownerProject.version()));
        }
    }

    private Fixture createFixture(ProfileVisibility inviteeVisibility) {
        User admin = createUser("admin", "ADMIN");
        User owner = createUser("owner", "STUDENT");
        User invitee = createUser("invitee", "FACULTY");
        Affiliation ownerAffiliation = createVerifiedAffiliation(owner, AffiliationType.STUDENT, admin);
        Affiliation inviteeAffiliation = createVerifiedAffiliation(invitee, AffiliationType.FACULTY, admin);
        createProfile(owner, ProfileVisibility.PRIVATE);
        createProfile(invitee, inviteeVisibility);

        ResearchProjectResponse project = projectService.createProject(owner.getId(),
                new ResearchProjectCreateRequest(
                        ownerAffiliation.getId(), null,
                        "Dialect Aware Speech Research", "Research goal for the collaboration test.",
                        "Natural Language Processing", ResearchProjectStage.IDEA,
                        LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)
                ));
        return new Fixture(owner, invitee, ownerAffiliation, inviteeAffiliation, project.id());
    }

    private User createUser(String prefix, String roleCode) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = new User();
        user.setUsername("it" + suffix);
        user.setEmail(prefix + suffix + "@project-invitation.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role);
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
        entityManager.flush();
        return user;
    }

    private Affiliation createPendingAffiliation(User user, AffiliationType type) {
        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("CSE");
        affiliation.setAffiliationType(type);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        affiliation.setCurrent(true);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();
        return affiliation;
    }

    private Affiliation createVerifiedAffiliation(User user, AffiliationType type, User admin) {
        Affiliation affiliation = new Affiliation();
        affiliation.setUser(user);
        affiliation.setInstitutionCode(DIU_CODE);
        affiliation.setInstitutionName("Daffodil International University");
        affiliation.setDepartmentName("Computer Science and Engineering");
        affiliation.setProgramName("CSE");
        affiliation.setAffiliationType(type);
        affiliation.setVerificationStatus(AffiliationVerificationStatus.VERIFIED);
        affiliation.setCurrent(true);
        affiliation.setVerifiedAt(Instant.now());
        affiliation.setVerifiedBy(admin);
        affiliation.setSubmittedAt(Instant.now());
        entityManager.persist(affiliation);
        entityManager.flush();
        VerificationRecord record = new VerificationRecord();
        record.setUser(user);
        record.setAffiliation(affiliation);
        record.setClaimType(type == AffiliationType.STUDENT
                ? com.researchconnect.enums.VerificationClaimType.STUDENT_AFFILIATION
                : com.researchconnect.enums.VerificationClaimType.FACULTY_AFFILIATION);
        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(com.researchconnect.enums.VerificationStatus.VERIFIED);
        record.setReviewer(admin);
        record.setReviewedAt(Instant.now());
        entityManager.persist(record);
        entityManager.flush();
        return affiliation;
    }

    private void createProfile(User user, ProfileVisibility visibility) {
        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(user);
        profile.setDisplayName("Researcher " + user.getUsername());
        profile.setBiography("Profile for Project invitation integration testing.");
        profile.setProfileVisibility(visibility);
        entityManager.persist(profile);
        entityManager.flush();
    }

    private record Fixture(
            User owner,
            User invitee,
            Affiliation ownerAffiliation,
            Affiliation inviteeAffiliation,
            UUID projectId
    ) {}
}
