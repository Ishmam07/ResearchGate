package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.dto.ResearchProjectInvitationDecisionRequest;
import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.entity.Affiliation;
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
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.enums.VerificationClaimType;
import com.researchconnect.enums.VerificationStatus;
import com.researchconnect.repository.DirectMessageConversationRepository;
import com.researchconnect.repository.DirectMessageRepository;
import com.researchconnect.service.DirectMessageService;
import com.researchconnect.service.ResearchProjectInvitationService;
import com.researchconnect.service.ResearchProjectService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProjectDirectMessageServiceIntegrationTest {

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
    private DirectMessageService directMessageService;

    @Autowired
    private DirectMessageConversationRepository conversationRepository;

    @Autowired
    private DirectMessageRepository messageRepository;

    @BeforeEach
    void verifyTestDatabase() {
        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();
        assertEquals("researchconnect_test", databaseName,
                "Project Direct Message tests must never use a development database.");
    }

    @Test
    void ownerAndActiveMemberShareOnePersistentProjectConversationWithUnreadAndReadState() {
        Fixture fixture = createAcceptedMemberFixture();

        var ownerThread = directMessageService.startProjectConversation(
                fixture.owner().getId(), fixture.projectId(), fixture.member().getId());
        var memberThread = directMessageService.startProjectConversation(
                fixture.member().getId(), fixture.projectId(), null);

        assertEquals(ownerThread.id(), memberThread.id());
        assertEquals("PROJECT", memberThread.conversationType());
        assertEquals(fixture.projectId(), memberThread.projectId());
        assertEquals(1, conversationRepository.countByProject_IdAndApplicant_Id(
                fixture.projectId(), fixture.member().getId()));

        assertTrue(conversationRepository.findPeerUsernames(fixture.member().getId())
                .contains(fixture.owner().getUsername()));
        assertTrue(conversationRepository.findPeerUsernames(fixture.owner().getId())
                .contains(fixture.member().getUsername()));

        var sent = directMessageService.sendMessage(
                fixture.member().getId(), memberThread.id(),
                new SendDirectMessageRequest("  Please review the experiment plan.  "));
        assertEquals("Please review the experiment plan.", sent.message().content());
        assertEquals(1, messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                memberThread.id(), fixture.owner().getId()));
        assertEquals(1, directMessageService.getUnreadMessageCount(fixture.owner().getId()));
        assertEquals(0, directMessageService.getUnreadMessageCount(fixture.member().getId()));

        entityManager.flush();
        entityManager.clear();

        var ownerHistory = directMessageService.getMessages(
                fixture.owner().getId(), ownerThread.id(), 0, 50);
        assertEquals(1, ownerHistory.totalElements());
        assertEquals("Please review the experiment plan.", ownerHistory.content().get(0).content());
        assertEquals(fixture.member().getId(), ownerHistory.content().get(0).senderUserId());

        directMessageService.markConversationRead(fixture.owner().getId(), ownerThread.id());
        entityManager.flush();
        entityManager.clear();
        assertEquals(0, messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                ownerThread.id(), fixture.owner().getId()));
        assertEquals(0, directMessageService.getUnreadMessageCount(fixture.owner().getId()));

        var memberInbox = directMessageService.getMyConversations(fixture.member().getId(), 0, 20);
        assertEquals(1, memberInbox.totalElements());
        assertEquals("PROJECT", memberInbox.content().get(0).conversationType());
    }

    @Test
    void ownerCannotStartThreadWithNonMemberAndMemberCannotTargetAnotherMember() {
        Fixture fixture = createAcceptedMemberFixture();
        User outsider = createUser("outsider", "STUDENT");
        Affiliation outsiderAffiliation = createVerifiedAffiliation(outsider, AffiliationType.STUDENT, fixture.admin());
        assertNotNull(outsiderAffiliation);

        assertThrows(ResponseStatusException.class, () -> directMessageService.startProjectConversation(
                fixture.owner().getId(), fixture.projectId(), outsider.getId()));

        assertThrows(ResponseStatusException.class, () -> directMessageService.startProjectConversation(
                fixture.member().getId(), fixture.projectId(), outsider.getId()));

        assertEquals(0, conversationRepository.countByProject_IdAndApplicant_Id(
                fixture.projectId(), outsider.getId()));
    }

    @Test
    void removingProjectMemberRevokesThreadAccessForBothSides() {
        Fixture fixture = createAcceptedMemberFixture();
        var thread = directMessageService.startProjectConversation(
                fixture.owner().getId(), fixture.projectId(), fixture.member().getId());
        directMessageService.sendMessage(
                fixture.owner().getId(), thread.id(),
                new SendDirectMessageRequest("Project kickoff details."));

        var team = invitationService.getProjectTeam(fixture.owner().getId(), fixture.projectId());
        assertEquals(1, team.members().size());
        invitationService.removeMember(
                fixture.owner().getId(), fixture.projectId(), team.members().get(0).id());

        assertThrows(ResponseStatusException.class, () -> directMessageService.getMessages(
                fixture.member().getId(), thread.id(), 0, 20));
        assertThrows(ResponseStatusException.class, () -> directMessageService.getMessages(
                fixture.owner().getId(), thread.id(), 0, 20));
        assertThrows(ResponseStatusException.class, () -> directMessageService.sendMessage(
                fixture.owner().getId(), thread.id(), new SendDirectMessageRequest("After removal.")));
        assertEquals(0, directMessageService.getMyConversations(
                fixture.owner().getId(), 0, 20).totalElements());
    }

    @Test
    void accountPseudonymizationRedactsMessagesAuthoredByDeletedUser() {
        Fixture fixture = createAcceptedMemberFixture();
        var thread = directMessageService.startProjectConversation(
                fixture.member().getId(), fixture.projectId(), null);
        directMessageService.sendMessage(fixture.member().getId(), thread.id(),
                new SendDirectMessageRequest("A confidential personal message."));

        // Mirror the identity invariant enforced by V23 while triggering the
        // V38 database redaction trigger on the DELETED status transition.
        jdbcTemplate.update("""
                UPDATE users
                SET username = 'deleted_' || LEFT(REPLACE(id::text, '-', ''), 24),
                    email = 'deleted+' || id::text || '@deleted.invalid',
                    account_status = 'DELETED',
                    deleted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, fixture.member().getId());
        entityManager.flush();
        entityManager.clear();

        String content = jdbcTemplate.queryForObject(
                "SELECT content FROM direct_messages WHERE conversation_id = ?",
                String.class, thread.id());
        assertEquals("Message content redacted after account pseudonymization.", content);
    }

    private Fixture createAcceptedMemberFixture() {
        User admin = createUser("reviewer", "ADMIN");
        User owner = createUser("owner", "STUDENT");
        User member = createUser("member", "FACULTY");
        Affiliation ownerAffiliation = createVerifiedAffiliation(owner, AffiliationType.STUDENT, admin);
        Affiliation memberAffiliation = createVerifiedAffiliation(member, AffiliationType.FACULTY, admin);
        createProfile(owner, ProfileVisibility.PRIVATE);
        createProfile(member, ProfileVisibility.PUBLIC);

        var project = projectService.createProject(owner.getId(), new ResearchProjectCreateRequest(
                ownerAffiliation.getId(), null,
                "Project Membership Messaging Test", "Test Project-scoped messaging after invitation acceptance.",
                "Natural Language Processing", ResearchProjectStage.PLANNING,
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 12, 31)));

        var invitation = invitationService.createInvitation(owner.getId(), project.id(),
                new com.researchconnect.dto.ResearchProjectInvitationCreateRequest(member.getId(),
                        "Join the Project collaboration."));
        assertEquals(ResearchProjectInvitationStatus.PENDING, invitation.status());
        invitationService.decideInvitation(member.getId(), invitation.id(),
                new com.researchconnect.dto.ResearchProjectInvitationDecisionRequest(
                        ResearchProjectInvitationStatus.ACCEPTED));
        projectService.updateProjectStatus(owner.getId(), project.id(),
                new ResearchProjectStatusUpdateRequest(ResearchProjectStatus.ACTIVE, project.version()));

        return new Fixture(admin, owner, member, ownerAffiliation, memberAffiliation, project.id());
    }

    private User createUser(String prefix, String roleCode) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        User user = new User();
        user.setUsername("pdm" + suffix);
        user.setEmail(prefix + suffix + "@project-message.test");
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        entityManager.persist(user);
        entityManager.flush();
        Role role = entityManager.find(Role.class, roleCode);
        assertNotNull(role, "Required role must exist: " + roleCode);
        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(user.getId(), roleCode));
        userRole.setUser(user);
        userRole.setRole(role);
        entityManager.persist(userRole);
        entityManager.flush();
        return user;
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
                ? VerificationClaimType.STUDENT_AFFILIATION : VerificationClaimType.FACULTY_AFFILIATION);
        record.setVerificationMethod(ADMIN_ID_CARD_REVIEW);
        record.setStatus(VerificationStatus.VERIFIED);
        record.setReviewer(admin);
        record.setReviewedAt(Instant.now());
        entityManager.persist(record);
        entityManager.flush();
        return affiliation;
    }

    private void createProfile(User user, ProfileVisibility visibility) {
        ResearcherProfile profile = new ResearcherProfile();
        profile.setUser(user);
        profile.setDisplayName("Project Message " + user.getUsername());
        profile.setBiography("Profile for Project membership messaging integration tests.");
        profile.setProfileVisibility(visibility);
        entityManager.persist(profile);
        entityManager.flush();
    }

    private record Fixture(
            User admin, User owner, User member,
            Affiliation ownerAffiliation, Affiliation memberAffiliation,
            UUID projectId
    ) {}
}
