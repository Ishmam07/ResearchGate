package com.researchconnect.controller;

import com.researchconnect.dto.ResearchProjectInvitationCreateRequest;
import com.researchconnect.dto.ResearchProjectInvitationDecisionRequest;
import com.researchconnect.dto.ResearchProjectInvitationPageResponse;
import com.researchconnect.dto.ResearchProjectInvitationResponse;
import com.researchconnect.dto.ResearchProjectMemberResponse;
import com.researchconnect.dto.ResearchProjectTeamResponse;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.ResearchProjectInvitationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ResearchProjectInvitationController {

    private final ResearchProjectInvitationService invitationService;

    public ResearchProjectInvitationController(ResearchProjectInvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @PostMapping("/research-projects/{projectId}/invitations")
    public ResponseEntity<ResearchProjectInvitationResponse> createInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId,
            @Valid @RequestBody ResearchProjectInvitationCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                invitationService.createInvitation(principal.getUserId(), projectId, request)
        );
    }

    @GetMapping("/project-invitations/me")
    public ResponseEntity<ResearchProjectInvitationPageResponse> getMyInvitations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) ResearchProjectInvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(invitationService.getMyInvitations(principal.getUserId(), status, page, size));
    }

    @PostMapping("/project-invitations/{invitationId}/decision")
    public ResponseEntity<ResearchProjectInvitationResponse> decideInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID invitationId,
            @Valid @RequestBody ResearchProjectInvitationDecisionRequest request
    ) {
        return ResponseEntity.ok(invitationService.decideInvitation(principal.getUserId(), invitationId, request));
    }

    @GetMapping("/research-projects/{projectId}/invitations")
    public ResponseEntity<ResearchProjectInvitationPageResponse> getProjectInvitations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId,
            @RequestParam(required = false) ResearchProjectInvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(invitationService.getProjectInvitations(principal.getUserId(), projectId, status, page, size));
    }

    @PostMapping("/research-projects/{projectId}/invitations/{invitationId}/cancel")
    public ResponseEntity<ResearchProjectInvitationResponse> cancelInvitation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId,
            @PathVariable UUID invitationId
    ) {
        return ResponseEntity.ok(invitationService.cancelInvitation(principal.getUserId(), projectId, invitationId));
    }

    @GetMapping("/research-projects/{projectId}/team")
    public ResponseEntity<ResearchProjectTeamResponse> getProjectTeam(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId
    ) {
        return ResponseEntity.ok(invitationService.getProjectTeam(principal.getUserId(), projectId));
    }

    @DeleteMapping("/research-projects/{projectId}/members/{memberId}")
    public ResponseEntity<ResearchProjectMemberResponse> removeMember(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID projectId,
            @PathVariable UUID memberId
    ) {
        return ResponseEntity.ok(invitationService.removeMember(principal.getUserId(), projectId, memberId));
    }
    @GetMapping("/project-invitations/sent")
    public ResponseEntity<ResearchProjectInvitationPageResponse> getSentInvitations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) ResearchProjectInvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                invitationService.getSentInvitations(
                        principal.getUserId(),
                        status,
                        page,
                        size
                )
        );
    }

}
