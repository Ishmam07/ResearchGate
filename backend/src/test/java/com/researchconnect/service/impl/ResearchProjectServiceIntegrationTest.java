
package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.dto.OpportunityManagementPageResponse;
import com.researchconnect.dto.OpportunityRoleRequest;
import com.researchconnect.dto.ProjectMilestoneCreateRequest;
import com.researchconnect.dto.ProjectMilestoneResponse;
import com.researchconnect.dto.ProjectMilestoneUpdateRequest;
import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectUpdateRequest;
import com.researchconnect.entity.Affiliation;
import com.researchconnect.entity.Role;
import com.researchconnect.entity.User;
import com.researchconnect.entity.UserRole;
import com.researchconnect.entity.UserRoleId;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityConfidentialityLevel;
import com.researchconnect.enums.OpportunityProjectStage;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.enums.OpportunityVisibility;
import com.researchconnect.enums.ProjectMilestoneStatus;
import com.researchconnect.enums.ResearchProjectStage;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.service.ResearchOpportunityService;
import com.researchconnect.service.ResearchProjectService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ResearchProjectServiceIntegrationTest {

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ResearchProjectService projectService;

    @Autowired
    private ResearchOpportunityService opportunityService;

    @BeforeEach
    void verifyTestDatabase() {

        String databaseName = (String) entityManager
                .createNativeQuery("SELECT current_database()")
                .getSingleResult();

        assertEquals(
                "researchconnect_test",
                databaseName,
                "Integration tests must never run against a non-test database."
        );
    }

    @Test
    void studentCanCreatePrivateProjectWithPendingDiuAffiliation() {

        Fixture student = createResearcher(
                "projectcreator",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse project =
                projectService.createProject(
                        student.user().getId(),
                        createRequest(student.affiliation().getId())
                );

        assertNotNull(project.id());
        assertEquals(student.user().getId(), project.ownerUserId());
        assertEquals(
                student.affiliation().getId(),
                project.ownerAffiliationId()
        );
        assertEquals(ResearchProjectStatus.DRAFT, project.status());
        assertEquals(
                ResearchProjectStage.IDEA,
                project.projectStage()
        );
        assertEquals(
                "Injection Molding Defect Analysis",
                project.title()
        );
        assertTrue(project.milestones().isEmpty());
    }

    @Test
    void anotherResearcherCannotReadOwnedProject() {

        Fixture owner = createResearcher(
                "projectowner",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        Fixture otherResearcher = createResearcher(
                "projectoutsider",
                AccountStatus.ACTIVE,
                "FACULTY",
                "DIU"
        );

        ResearchProjectResponse project =
                projectService.createProject(
                        owner.user().getId(),
                        createRequest(owner.affiliation().getId())
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> projectService.getMyProject(
                                otherResearcher.user().getId(),
                                project.id()
                        )
                );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void adminCannotCreateResearchProject() {

        User admin = createUserWithRole(
                "projectadmin",
                AccountStatus.ACTIVE,
                "ADMIN"
        );

        ResearchProjectCreateRequest request =
                createRequest(UUID.randomUUID());

        assertThrows(
                AccessDeniedException.class,
                () -> projectService.createProject(
                        admin.getId(),
                        request
                )
        );
    }

    @Test
    void nonDiuAffiliationCannotCreateProject() {

        Fixture researcher = createResearcher(
                "projectotherinstitution",
                AccountStatus.ACTIVE,
                "STUDENT",
                "OTHER"
        );

        assertThrows(
                AccessDeniedException.class,
                () -> projectService.createProject(
                        researcher.user().getId(),
                        createRequest(
                                researcher.affiliation().getId()
                        )
                )
        );
    }

    @Test
    void staleExpectedVersionIsRejected() {

        Fixture researcher = createResearcher(
                "projectstaleversion",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse project =
                projectService.createProject(
                        researcher.user().getId(),
                        createRequest(
                                researcher.affiliation().getId()
                        )
                );

        ResearchProjectUpdateRequest updateRequest =
                new ResearchProjectUpdateRequest(
                        "Updated Research Project Title",
                        "Updated research goal",
                        "Artificial Intelligence",
                        ResearchProjectStage.PLANNING,
                        LocalDate.of(2027, 1, 1),
                        LocalDate.of(2027, 12, 31),
                        project.version() + 1
                );

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> projectService.updateProject(
                                researcher.user().getId(),
                                project.id(),
                                updateRequest
                        )
                );

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void projectLifecycleAllowsActivationAndRejectsInvalidTransition() {

        Fixture researcher = createResearcher(
                "projectlifecycle",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse draft =
                projectService.createProject(
                        researcher.user().getId(),
                        createRequest(
                                researcher.affiliation().getId()
                        )
                );

        ResearchProjectResponse active =
                projectService.updateProjectStatus(
                        researcher.user().getId(),
                        draft.id(),
                        new ResearchProjectStatusUpdateRequest(
                                ResearchProjectStatus.ACTIVE,
                                draft.version()
                        )
                );

        assertEquals(ResearchProjectStatus.ACTIVE, active.status());
        assertNotNull(active.activatedAt());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> projectService.updateProjectStatus(
                                researcher.user().getId(),
                                draft.id(),
                                new ResearchProjectStatusUpdateRequest(
                                        ResearchProjectStatus.DRAFT,
                                        active.version()
                                )
                        )
                );

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void milestoneCanBeCreatedAndCompleted() {

        Fixture researcher = createResearcher(
                "projectmilestone",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse project =
                projectService.createProject(
                        researcher.user().getId(),
                        createRequest(
                                researcher.affiliation().getId()
                        )
                );

        ProjectMilestoneResponse milestone =
                projectService.createMilestone(
                        researcher.user().getId(),
                        project.id(),
                        new ProjectMilestoneCreateRequest(
                                "Complete literature review",
                                "Review and document relevant papers.",
                                LocalDate.of(2027, 2, 1),
                                0
                        )
                );

        assertNotNull(milestone.id());
        assertEquals(project.id(), milestone.projectId());
        assertEquals(
                ProjectMilestoneStatus.PLANNED,
                milestone.status()
        );
        assertNull(milestone.completedAt());

        ProjectMilestoneResponse completed =
                projectService.updateMilestone(
                        researcher.user().getId(),
                        project.id(),
                        milestone.id(),
                        new ProjectMilestoneUpdateRequest(
                                milestone.title(),
                                milestone.description(),
                                milestone.dueDate(),
                                ProjectMilestoneStatus.COMPLETED,
                                milestone.displayOrder(),
                                milestone.version()
                        )
                );

        assertEquals(
                ProjectMilestoneStatus.COMPLETED,
                completed.status()
        );
        assertNotNull(completed.completedAt());
    }

    @Test
    void opportunityFirstConversionLinksTheCampaignBackToTheCreatedProject() {

        Fixture owner = createResearcher(
                "projectfromopportunity",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        OpportunityDraftResponse sourceOpportunity = opportunityService.createDraft(
                owner.user().getId(),
                recruitmentDraft(owner.affiliation().getId())
        );

        OpportunityManagementPageResponse standalonePage = opportunityService.getMyOpportunities(
                owner.user().getId(), null, null, 0, 20
        );
        assertEquals(1, standalonePage.totalElements());
        assertNull(standalonePage.content().get(0).researchProjectId());

        ResearchProjectResponse project = projectService.createProject(
                owner.user().getId(),
                new ResearchProjectCreateRequest(
                        owner.affiliation().getId(),
                        sourceOpportunity.id(),
                        "Project Converted From Opportunity",
                        "The recruitment-first entry path must link both records.",
                        "Artificial Intelligence",
                        ResearchProjectStage.PLANNING,
                        LocalDate.of(2027, 1, 1),
                        LocalDate.of(2027, 12, 31)
                )
        );

        assertEquals(sourceOpportunity.id(), project.recruitmentOpportunities().get(0).id());
        assertEquals(sourceOpportunity.id(), project.sourceOpportunityId());
        assertEquals("Collaborators for the research project", project.sourceOpportunityTitle());

        OpportunityManagementPageResponse linkedPage = opportunityService.getMyOpportunities(
                owner.user().getId(), null, null, 0, 20
        );
        assertEquals(1, linkedPage.totalElements());
        assertEquals(project.id(), linkedPage.content().get(0).researchProjectId());

        entityManager.flush();
        entityManager.clear();

        OpportunityDraftResponse linkedOpportunity = opportunityService.getMyOpportunity(
                owner.user().getId(),
                sourceOpportunity.id()
        );
        assertEquals(project.id(), linkedOpportunity.researchProjectId());
        assertEquals(project.title(), linkedOpportunity.researchProjectTitle());

        ResearchProjectResponse reloaded = projectService.getMyProject(
                owner.user().getId(),
                project.id()
        );
        assertEquals(1, reloaded.recruitmentOpportunities().size());

        ResearchProjectResponse cancelled = projectService.updateProjectStatus(
                owner.user().getId(),
                project.id(),
                new ResearchProjectStatusUpdateRequest(
                        ResearchProjectStatus.CANCELLED,
                        reloaded.version()
                )
        );
        assertEquals(OpportunityStatus.CANCELLED, cancelled.recruitmentOpportunities().get(0).status());
    }


    @Test
    void projectOwnerCanCreateLinkedRecruitmentDraftAndReadItFromProject() {

        Fixture owner = createResearcher(
                "projectrecruitmentowner",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse project = projectService.createProject(
                owner.user().getId(),
                createRequest(owner.affiliation().getId())
        );

        OpportunityDraftResponse draft = opportunityService.createDraftForProject(
                owner.user().getId(),
                project.id(),
                recruitmentDraft(owner.affiliation().getId())
        );

        assertNotNull(draft.id());
        assertEquals(OpportunityStatus.DRAFT, draft.status());
        assertEquals(project.id(), draft.researchProjectId());
        assertEquals(project.title(), draft.researchProjectTitle());

        entityManager.flush();
        entityManager.clear();

        ResearchProjectResponse refreshed = projectService.getMyProject(
                owner.user().getId(),
                project.id()
        );

        assertEquals(1, refreshed.recruitmentOpportunities().size());
        assertEquals(draft.id(), refreshed.recruitmentOpportunities().get(0).id());
        assertEquals(OpportunityStatus.DRAFT, refreshed.recruitmentOpportunities().get(0).status());
    }

    @Test
    void cancellingProjectAlsoCancelsItsRecruitmentDraft() {

        Fixture owner = createResearcher(
                "projectrecruitmentterminal",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );
        ResearchProjectResponse project = projectService.createProject(
                owner.user().getId(),
                createRequest(owner.affiliation().getId())
        );
        OpportunityDraftResponse draft = opportunityService.createDraftForProject(
                owner.user().getId(),
                project.id(),
                recruitmentDraft(owner.affiliation().getId())
        );

        ResearchProjectResponse cancelled = projectService.updateProjectStatus(
                owner.user().getId(),
                project.id(),
                new ResearchProjectStatusUpdateRequest(
                        ResearchProjectStatus.CANCELLED,
                        project.version()
                )
        );

        assertEquals(ResearchProjectStatus.CANCELLED, cancelled.status());
        assertEquals(1, cancelled.recruitmentOpportunities().size());
        assertEquals(draft.id(), cancelled.recruitmentOpportunities().get(0).id());
        assertEquals(OpportunityStatus.CANCELLED, cancelled.recruitmentOpportunities().get(0).status());
    }

    @Test
    void anotherResearcherCannotAttachRecruitmentToOwnersProject() {

        Fixture owner = createResearcher(
                "projectrecruitmentrealowner",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );
        Fixture outsider = createResearcher(
                "projectrecruitmentoutsider",
                AccountStatus.ACTIVE,
                "FACULTY",
                "DIU"
        );

        ResearchProjectResponse project = projectService.createProject(
                owner.user().getId(),
                createRequest(owner.affiliation().getId())
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> opportunityService.createDraftForProject(
                        outsider.user().getId(),
                        project.id(),
                        recruitmentDraft(outsider.affiliation().getId())
                )
        );

        assertEquals(404, exception.getStatusCode().value());
    }

    @Test
    void projectLinkedRecruitmentCannotBeConvertedIntoAnotherProject() {

        Fixture owner = createResearcher(
                "projectrecruitmentconversion",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse originalProject = projectService.createProject(
                owner.user().getId(),
                createRequest(owner.affiliation().getId())
        );
        OpportunityDraftResponse linkedDraft = opportunityService.createDraftForProject(
                owner.user().getId(),
                originalProject.id(),
                recruitmentDraft(owner.affiliation().getId())
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> projectService.createProject(
                        owner.user().getId(),
                        new ResearchProjectCreateRequest(
                                owner.affiliation().getId(),
                                linkedDraft.id(),
                                "Second Project From Linked Campaign",
                                "This conversion must be rejected.",
                                "Artificial Intelligence",
                                ResearchProjectStage.IDEA,
                                LocalDate.of(2027, 1, 1),
                                LocalDate.of(2027, 12, 31)
                        )
                )
        );

        assertEquals(409, exception.getStatusCode().value());
    }

    @Test
    void inactiveAccountCannotReadProject() {

        Fixture researcher = createResearcher(
                "projectinactive",
                AccountStatus.ACTIVE,
                "STUDENT",
                "DIU"
        );

        ResearchProjectResponse project =
                projectService.createProject(
                        researcher.user().getId(),
                        createRequest(
                                researcher.affiliation().getId()
                        )
                );

        researcher.user().setAccountStatus(AccountStatus.DEACTIVATED);
        entityManager.flush();
        entityManager.clear();

        assertThrows(
                AccessDeniedException.class,
                () -> projectService.getMyProject(
                        researcher.user().getId(),
                        project.id()
                )
        );
    }


    // =====================================================
    // TEST FIXTURES
    // =====================================================

    private OpportunityDraftRequest recruitmentDraft(UUID affiliationId) {
        return new OpportunityDraftRequest(
                affiliationId,
                "Collaborators for the research project",
                "Recruit researchers to help execute this research project.",
                "Research context and planned methodology.",
                "Find suitable collaborators to address the project question.",
                "Artificial Intelligence",
                OpportunityProjectStage.PLANNING,
                "Review literature and build a reproducible prototype.",
                "A documented prototype and evaluation report.",
                BigDecimal.valueOf(4),
                12,
                LocalDate.of(2027, 1, 1),
                Instant.now().plusSeconds(60L * 60 * 24 * 30),
                "Authorship and credit will follow documented contributions.",
                "Do not upload private or unpublished participant data.",
                OpportunityConfidentialityLevel.STANDARD,
                OpportunityVisibility.CAMPUS,
                List.of(new OpportunityRoleRequest(
                        "NLP Researcher",
                        "Assist with research and prototype evaluation.",
                        "Literature review, experiments and documentation.",
                        1,
                        0,
                        List.of()
                )),
                List.of()
        );
    }

    private ResearchProjectCreateRequest createRequest(
            UUID affiliationId
    ) {

        return new ResearchProjectCreateRequest(
                affiliationId,
                null,
                "Injection Molding Defect Analysis",
                "Study robust methods for identifying product defects.",
                "Manufacturing and Artificial Intelligence",
                ResearchProjectStage.IDEA,
                LocalDate.of(2027, 1, 1),
                LocalDate.of(2027, 12, 31)
        );
    }


    private Fixture createResearcher(
            String prefix,
            AccountStatus accountStatus,
            String roleCode,
            String institutionCode
    ) {

        User user = createUserWithRole(
                prefix,
                accountStatus,
                roleCode
        );

        Affiliation affiliation = new Affiliation();

        affiliation.setUser(user);
        affiliation.setInstitutionCode(institutionCode);
        affiliation.setInstitutionName(
                "DIU".equals(institutionCode)
                        ? "Daffodil International University"
                        : "Other Institution"
        );
        affiliation.setDepartmentName(
                "Computer Science and Engineering"
        );
        affiliation.setProgramName("BSc in CSE");
        affiliation.setAffiliationType(
                "FACULTY".equals(roleCode)
                        ? AffiliationType.FACULTY
                        : AffiliationType.STUDENT
        );
        affiliation.setVerificationStatus(
                AffiliationVerificationStatus.PENDING
        );
        affiliation.setCurrent(true);
        affiliation.setSubmittedAt(Instant.now());

        entityManager.persist(affiliation);
        entityManager.flush();

        return new Fixture(user, affiliation);
    }


    private User createUserWithRole(
            String prefix,
            AccountStatus accountStatus,
            String roleCode
    ) {

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12);

        User user = new User();

        user.setUsername("it" + suffix);
        user.setEmail(
                prefix + suffix + "@integration.researchconnect.test"
        );
        user.setPasswordHash("integration-test-password-hash");
        user.setAccountStatus(accountStatus);
        user.setEmailVerifiedAt(Instant.now());

        entityManager.persist(user);
        entityManager.flush();

        Role role = entityManager.find(Role.class, roleCode);

        assertNotNull(
                role,
                "Required role must exist in the test database: " + roleCode
        );

        UserRole userRole = new UserRole();

        userRole.setId(new UserRoleId(user.getId(), role.getCode()));
        userRole.setUser(user);
        userRole.setRole(role);

        entityManager.persist(userRole);
        entityManager.flush();

        return user;
    }


    private record Fixture(
            User user,
            Affiliation affiliation
    ) {
    }
}
