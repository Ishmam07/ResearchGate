package com.researchconnect.service;

import com.researchconnect.dto.ResearcherProfileAvailabilityRequest;
import com.researchconnect.dto.ResearcherProfileAvailabilityResponse;
import com.researchconnect.dto.ResearcherProfileRequest;
import com.researchconnect.dto.ResearcherProfileResponse;

import java.util.UUID;

public interface ResearcherProfileService {

    ResearcherProfileResponse createProfile(
            UUID authenticatedUserId,
            ResearcherProfileRequest request
    );

    ResearcherProfileResponse getMyProfile(
            UUID authenticatedUserId
    );

    ResearcherProfileResponse updateProfile(
            UUID authenticatedUserId,
            ResearcherProfileRequest request
    );

    ResearcherProfileAvailabilityResponse getMyAvailability(
            UUID authenticatedUserId
    );

    ResearcherProfileAvailabilityResponse updateMyAvailability(
            UUID authenticatedUserId,
            ResearcherProfileAvailabilityRequest request
    );
}