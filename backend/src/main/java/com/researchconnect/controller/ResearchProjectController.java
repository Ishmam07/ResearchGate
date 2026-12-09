
package com.researchconnect.controller;

import com.researchconnect.dto.ProjectMilestoneCreateRequest;
import com.researchconnect.dto.ProjectMilestoneResponse;
import com.researchconnect.dto.ProjectMilestoneUpdateRequest;
import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectPageResponse;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.OpportunityDraftRequest;
import com.researchconnect.dto.OpportunityDraftResponse;
import com.researchconnect.dto.ResearchProjectUpdateRequest;
import com.researchconnect.enums.ResearchProjectStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.ResearchProjectService;
import com.researchconnect.service.ResearchOpportunityService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/research-projects")
public class ResearchProjectController {

    @Autowired
    private ResearchProjectService researchProjectService;

    @Autowired
    private ResearchOpportunityService researchOpportunityService;


    // =====================================================
    // CREATE PROJECT
    // =====================================================

    @PostMapping
    public ResponseEntity<ResearchProjectResponse> createProject(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            ResearchProjectCreateRequest request
    ) {

        ResearchProjectResponse response =
                researchProjectService.createProject(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // =====================================================
    // LIST MY PROJECTS
    // =====================================================

    @GetMapping
    public ResponseEntity<ResearchProjectPageResponse> listMyProjects(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @RequestParam(required = false)
            ResearchProjectStatus status,

            @RequestParam(required = false)
            String query,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        ResearchProjectPageResponse response =
                researchProjectService.listMyProjects(
                        principal.getUserId(),
                        status,
                        query,
                        page,
                        size
                );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // LIST PROJECTS SHARED WITH THE AUTHENTICATED MEMBER
    // =====================================================

    @GetMapping("/shared")
    public ResponseEntity<ResearchProjectPageResponse> listSharedProjects(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) ResearchProjectStatus status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(researchProjectService.listSharedProjects(
                principal.getUserId(), status, query, page, size
        ));
    }


    // =====================================================
    // GET PROJECT DETAILS
    // =====================================================

    @GetMapping("/{projectId}")
    public ResponseEntity<ResearchProjectResponse> getMyProject(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID projectId
    ) {

        ResearchProjectResponse response =
                researchProjectService.getMyProject(
                        principal.getUserId(),
                        projectId
                );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // UPDATE PROJECT
    // =====================================================

    @PutMapping("/{projectId}")
    public ResponseEntity<ResearchProjectResponse> updateProject(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID projectId,

            @Valid @RequestBody
            ResearchProjectUpdateRequest request
    ) {

        ResearchProjectResponse response =
                researchProjectService.updateProject(
                        principal.getUserId(),
                        projectId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // UPDATE PROJECT STATUS
    // =====================================================

    @PatchMapping("/{projectId}/status")
    public ResponseEntity<ResearchProjectResponse> updateProjectStatus(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID projectId,

            @Valid @RequestBody
            ResearchProjectStatusUpdateRequest request
    ) {

        ResearchProjectResponse response =
                researchProjectService.updateProjectStatus(
                        principal.getUserId(),
                        projectId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // CREATE PROJECT MILESTONE
    // =====================================================

    @PostMapping("/{projectId}/milestones")
    public ResponseEntity<ProjectMilestoneResponse> createMilestone(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID projectId,

            @Valid @RequestBody
            ProjectMilestoneCreateRequest request
    ) {

        ProjectMilestoneResponse response =
                researchProjectService.createMilestone(
                        principal.getUserId(),
                        projectId,
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }


    // =====================================================
    // UPDATE PROJECT MILESTONE
    // =====================================================

    @PutMapping("/{projectId}/milestones/{milestoneId}")
    public ResponseEntity<ProjectMilestoneResponse> updateMilestone(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID projectId,

            @PathVariable UUID milestoneId,

            @Valid @RequestBody
            ProjectMilestoneUpdateRequest request
    ) {

        ProjectMilestoneResponse response =
                researchProjectService.updateMilestone(
                        principal.getUserId(),
                        projectId,
                        milestoneId,
                        request
                );

        return ResponseEntity.ok(response);
    }


    // =====================================================
    // CREATE A RECRUITMENT DRAFT FROM THIS PRIVATE PROJECT
    // =====================================================

    @PostMapping("/{projectId}/opportunities/drafts")
    public ResponseEntity<OpportunityDraftResponse> createRecruitmentDraft(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId,
            @Valid @RequestBody OpportunityDraftRequest request
    ) {
        OpportunityDraftResponse response =
                researchOpportunityService.createDraftForProject(
                        principal.getUserId(), projectId, request
                );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
