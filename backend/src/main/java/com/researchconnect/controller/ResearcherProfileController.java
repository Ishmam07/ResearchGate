package com.researchconnect.controller;

import com.researchconnect.dto.ResearcherProfileAvailabilityRequest;
import com.researchconnect.dto.ResearcherProfileAvailabilityResponse;
import com.researchconnect.dto.ResearcherProfileRequest;
import com.researchconnect.dto.ResearcherProfileResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.ResearcherProfileService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.researchconnect.dto.ProfileVisibilityUpdateRequest;
import com.researchconnect.dto.ProfileVisibilityResponse;

@RestController
@RequestMapping("/api/v1/profiles/me")
public class ResearcherProfileController {

    @Autowired
    private ResearcherProfileService researcherProfileService;

    // ==========================================
    // CREATE MY PROFILE
    // ==========================================

    @PostMapping
    public ResponseEntity<ResearcherProfileResponse> createProfile(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            ResearcherProfileRequest request
    ) {

        ResearcherProfileResponse response =
                researcherProfileService.createProfile(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // ==========================================
    // GET MY PROFILE
    // ==========================================

    @GetMapping
    public ResponseEntity<ResearcherProfileResponse> getMyProfile(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal
    ) {

        ResearcherProfileResponse response =
                researcherProfileService.getMyProfile(
                        principal.getUserId()
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // UPDATE MY PROFILE
    // ==========================================

    @PutMapping
    public ResponseEntity<ResearcherProfileResponse> updateProfile(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            ResearcherProfileRequest request
    ) {

        ResearcherProfileResponse response =
                researcherProfileService.updateProfile(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // GET MY AVAILABILITY
    // ==========================================

    @GetMapping("/availability")
    public ResponseEntity<ResearcherProfileAvailabilityResponse>
    getMyAvailability(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal
    ) {

        ResearcherProfileAvailabilityResponse response =
                researcherProfileService.getMyAvailability(
                        principal.getUserId()
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
    // UPDATE MY AVAILABILITY
    // ==========================================

    @PutMapping("/availability")
    public ResponseEntity<ResearcherProfileAvailabilityResponse>
    updateMyAvailability(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            ResearcherProfileAvailabilityRequest request
    ) {

        ResearcherProfileAvailabilityResponse response =
                researcherProfileService.updateMyAvailability(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.ok(response);
    }

    // ==========================================
// UPDATE MY PROFILE VISIBILITY
// ==========================================

    @PutMapping("/visibility")
    public ResponseEntity<ProfileVisibilityResponse>
    updateMyProfileVisibility(
            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @Valid @RequestBody
            ProfileVisibilityUpdateRequest request
    ) {

        ProfileVisibilityResponse response =
                researcherProfileService.updateMyProfileVisibility(
                        principal.getUserId(),
                        request
                );

        return ResponseEntity.ok(response);
    }
}