
package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherProfileRequest;
import com.researchconnect.dto.ResearcherProfileResponse;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.ResearcherProfileFocusArea;
import com.researchconnect.entity.User;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.ResearcherProfileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ResearcherProfileServiceImpl
        implements ResearcherProfileService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResearcherProfileRepository researcherProfileRepository;

    // ==========================================
    // CREATE RESEARCHER PROFILE
    // ==========================================

    @Override
    @Transactional
    public ResearcherProfileResponse createProfile(
            UUID authenticatedUserId,
            ResearcherProfileRequest request
    ) {

        // ==========================================
        // 1. FIND AUTHENTICATED USER
        // ==========================================

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(
                        ProfileFlowException::userNotFound
                );

        // ==========================================
        // 2. CHECK EXISTING PROFILE
        // ==========================================

        if (researcherProfileRepository.existsById(
                authenticatedUserId
        )) {

            throw ProfileFlowException.profileAlreadyExists();
        }

        // ==========================================
        // 3. VALIDATE AND NORMALIZE INPUT
        // ==========================================

        String displayName =
                normalizeDisplayName(request.displayName());

        String biography =
                normalizeBiography(request.biography());

        List<String> fieldsOfInterest =
                normalizeFocusAreas(request.fieldsOfInterest());

        List<String> workingAreas =
                normalizeFocusAreas(request.workingAreas());

        // ==========================================
        // 4. CREATE PROFILE
        // ==========================================

        ResearcherProfile profile = new ResearcherProfile();

        profile.setUser(user);
        profile.setDisplayName(displayName);
        profile.setBiography(biography);
        profile.setProfileVisibility(ProfileVisibility.PRIVATE);

        // ==========================================
        // 5. ADD RESEARCH FOCUS AREAS
        // ==========================================

        addFocusAreas(
                profile,
                fieldsOfInterest,
                ResearchFocusCategory.INTEREST
        );

        addFocusAreas(
                profile,
                workingAreas,
                ResearchFocusCategory.WORK
        );

        // ==========================================
        // 6. SAVE PROFILE
        // ==========================================

        ResearcherProfile savedProfile =
                researcherProfileRepository.saveAndFlush(profile);

        return toResponse(savedProfile);
    }

    // ==========================================
    // GET MY RESEARCHER PROFILE
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public ResearcherProfileResponse getMyProfile(
            UUID authenticatedUserId
    ) {

        ResearcherProfile profile =
                researcherProfileRepository
                        .findWithFocusAreasByUserId(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        return toResponse(profile);
    }

    // ==========================================
    // UPDATE MY RESEARCHER PROFILE
    // ==========================================

    @Override
    @Transactional
    public ResearcherProfileResponse updateProfile(
            UUID authenticatedUserId,
            ResearcherProfileRequest request
    ) {

        // ==========================================
        // 1. FIND OWN PROFILE
        // ==========================================

        ResearcherProfile profile =
                researcherProfileRepository
                        .findWithFocusAreasByUserId(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        // ==========================================
        // 2. VALIDATE AND NORMALIZE INPUT
        // ==========================================

        String displayName =
                normalizeDisplayName(request.displayName());

        String biography =
                normalizeBiography(request.biography());

        List<String> fieldsOfInterest =
                normalizeFocusAreas(request.fieldsOfInterest());

        List<String> workingAreas =
                normalizeFocusAreas(request.workingAreas());

        // ==========================================
        // 3. UPDATE BASIC INFORMATION
        // ==========================================

        profile.setDisplayName(displayName);
        profile.setBiography(biography);

        // ==========================================
        // 4. REPLACE EXISTING FOCUS AREAS
        // ==========================================

        // orphanRemoval deletes the old database rows.
        profile.getFocusAreas().clear();

        addFocusAreas(
                profile,
                fieldsOfInterest,
                ResearchFocusCategory.INTEREST
        );

        addFocusAreas(
                profile,
                workingAreas,
                ResearchFocusCategory.WORK
        );

        // ==========================================
        // 5. SAVE UPDATED PROFILE
        // ==========================================

        ResearcherProfile updatedProfile =
                researcherProfileRepository.saveAndFlush(profile);

        return toResponse(updatedProfile);
    }

    // ==========================================
    // NORMALIZE DISPLAY NAME
    // ==========================================

    private String normalizeDisplayName(String displayName) {

        if (displayName == null) {
            throw ProfileFlowException.invalidProfileInput();
        }

        String normalized = displayName.strip();

        if (normalized.isBlank()
                || normalized.length() > 120
                || normalized.chars().anyMatch(Character::isISOControl)) {

            throw ProfileFlowException.invalidProfileInput();
        }

        return normalized;
    }

    // ==========================================
    // NORMALIZE BIOGRAPHY
    // ==========================================

    private String normalizeBiography(String biography) {

        if (biography == null) {
            return null;
        }

        String normalized = biography.strip();

        if (normalized.isEmpty()) {
            return null;
        }

        if (normalized.length() > 2000
                || normalized.chars().anyMatch(
                character ->
                        Character.isISOControl(character)
                                && character != '\n'
                                && character != '\r'
                                && character != '\t'
        )) {

            throw ProfileFlowException.invalidProfileInput();
        }

        return normalized;
    }

    // ==========================================
    // NORMALIZE RESEARCH FOCUS AREAS
    // ==========================================

    private List<String> normalizeFocusAreas(
            List<String> suppliedValues
    ) {

        if (suppliedValues == null || suppliedValues.isEmpty()) {
            return List.of();
        }

        if (suppliedValues.size() > 20) {
            throw ProfileFlowException.invalidProfileInput();
        }

        List<String> normalizedValues = new ArrayList<>();

        Set<String> uniqueValues = new LinkedHashSet<>();

        for (String suppliedValue : suppliedValues) {

            if (suppliedValue == null) {
                throw ProfileFlowException.invalidProfileInput();
            }

            String normalized = suppliedValue.strip();

            if (normalized.isBlank()
                    || normalized.length() > 120
                    || normalized.chars()
                    .anyMatch(Character::isISOControl)) {

                throw ProfileFlowException.invalidProfileInput();
            }

            String duplicateCheckKey =
                    normalized.toLowerCase(Locale.ROOT);

            if (!uniqueValues.add(duplicateCheckKey)) {
                throw ProfileFlowException.invalidProfileInput();
            }

            normalizedValues.add(normalized);
        }

        return normalizedValues;
    }

    // ==========================================
    // ADD FOCUS AREAS TO PROFILE
    // ==========================================

    private void addFocusAreas(
            ResearcherProfile profile,
            List<String> names,
            ResearchFocusCategory category
    ) {

        for (int index = 0; index < names.size(); index++) {

            ResearcherProfileFocusArea focusArea =
                    new ResearcherProfileFocusArea();

            focusArea.setResearcherProfile(profile);
            focusArea.setCategory(category);
            focusArea.setName(names.get(index));
            focusArea.setDisplayOrder(index);

            profile.getFocusAreas().add(focusArea);
        }
    }

    // ==========================================
    // CONVERT ENTITY TO RESPONSE
    // ==========================================

    private ResearcherProfileResponse toResponse(
            ResearcherProfile profile
    ) {

        List<String> fieldsOfInterest =
                profile.getFocusAreas()
                        .stream()
                        .filter(focusArea ->
                                focusArea.getCategory()
                                        == ResearchFocusCategory.INTEREST
                        )
                        .map(ResearcherProfileFocusArea::getName)
                        .toList();

        List<String> workingAreas =
                profile.getFocusAreas()
                        .stream()
                        .filter(focusArea ->
                                focusArea.getCategory()
                                        == ResearchFocusCategory.WORK
                        )
                        .map(ResearcherProfileFocusArea::getName)
                        .toList();

        return new ResearcherProfileResponse(
                profile.getUserId(),
                profile.getUser().getUsername(),
                profile.getDisplayName(),
                profile.getBiography(),
                profile.getProfileVisibility(),
                fieldsOfInterest,
                workingAreas,
                profile.getUpdatedAt()
        );
    }
}
