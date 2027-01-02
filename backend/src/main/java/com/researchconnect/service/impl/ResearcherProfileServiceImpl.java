package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherProfileAvailabilityRequest;
import com.researchconnect.dto.ResearcherProfileAvailabilityResponse;
import com.researchconnect.dto.ResearcherProfileAvailabilitySlotRequest;
import com.researchconnect.dto.ResearcherProfileAvailabilitySlotResponse;
import com.researchconnect.dto.ResearcherProfileRequest;
import com.researchconnect.dto.ResearcherProfileResponse;
import com.researchconnect.dto.ProfileVisibilityUpdateRequest;
import com.researchconnect.dto.ProfileVisibilityResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.repository.AffiliationRepository;
import org.springframework.security.access.AccessDeniedException;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.ResearcherProfileAvailability;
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

import java.net.URI;
import java.net.URISyntaxException;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class ResearcherProfileServiceImpl
        implements ResearcherProfileService {

    private static final String DIU_INSTITUTION_CODE = "DIU";

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResearcherProfileRepository researcherProfileRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    // ==========================================
    // CREATE RESEARCHER PROFILE
    // ==========================================

    @Override
    @Transactional
    public ResearcherProfileResponse createProfile(
            UUID authenticatedUserId,
            ResearcherProfileRequest request
    ) {

        User user = requireActiveUserForUpdate(authenticatedUserId);

        if (researcherProfileRepository.existsById(
                authenticatedUserId
        )) {

            throw ProfileFlowException.profileAlreadyExists();
        }

        String displayName =
                normalizeDisplayName(request.displayName());

        String biography =
                normalizeBiography(request.biography());

        List<String> fieldsOfInterest =
                normalizeFocusAreas(request.fieldsOfInterest());

        List<String> workingAreas =
                normalizeFocusAreas(request.workingAreas());

        List<String> skills =
                normalizeFocusAreas(request.skills());

        List<String> researchGoals =
                normalizeFocusAreas(request.researchGoals());

        List<String> researchMethods =
                normalizeFocusAreas(request.researchMethods());

        List<String> researchTools =
                normalizeFocusAreas(request.researchTools());

        ResearcherProfile profile = new ResearcherProfile();

        profile.setUser(user);
        profile.setDisplayName(displayName);
        profile.setBiography(biography);
        profile.setAvatarUrl(normalizeAvatarUrl(request.avatarUrl()));
        profile.setProfileVisibility(ProfileVisibility.PRIVATE);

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

        addFocusAreas(
                profile,
                skills,
                ResearchFocusCategory.SKILL
        );

        addFocusAreas(
                profile,
                researchGoals,
                ResearchFocusCategory.GOAL
        );

        addFocusAreas(
                profile,
                researchMethods,
                ResearchFocusCategory.METHOD
        );

        addFocusAreas(
                profile,
                researchTools,
                ResearchFocusCategory.TOOL
        );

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

        requireActiveUserForUpdate(authenticatedUserId);

        ResearcherProfile profile =
                researcherProfileRepository
                        .findWithFocusAreasByUserId(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        String displayName =
                normalizeDisplayName(request.displayName());

        String biography =
                normalizeBiography(request.biography());

        List<String> fieldsOfInterest =
                normalizeFocusAreas(request.fieldsOfInterest());

        List<String> workingAreas =
                normalizeFocusAreas(request.workingAreas());

        List<String> skills =
                normalizeFocusAreas(request.skills());

        List<String> researchGoals =
                normalizeFocusAreas(request.researchGoals());

        List<String> researchMethods =
                normalizeFocusAreas(request.researchMethods());

        List<String> researchTools =
                normalizeFocusAreas(request.researchTools());

        profile.setDisplayName(displayName);
        profile.setBiography(biography);
        if (request.avatarUrl() != null) {
            profile.setAvatarUrl(normalizeAvatarUrl(request.avatarUrl()));
        }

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

        addFocusAreas(
                profile,
                skills,
                ResearchFocusCategory.SKILL
        );

        addFocusAreas(
                profile,
                researchGoals,
                ResearchFocusCategory.GOAL
        );

        addFocusAreas(
                profile,
                researchMethods,
                ResearchFocusCategory.METHOD
        );

        addFocusAreas(
                profile,
                researchTools,
                ResearchFocusCategory.TOOL
        );

        ResearcherProfile updatedProfile =
                researcherProfileRepository.saveAndFlush(profile);

        return toResponse(updatedProfile);
    }

    // ==========================================
    // GET MY AVAILABILITY
    // ==========================================

    @Override
    @Transactional(readOnly = true)
    public ResearcherProfileAvailabilityResponse getMyAvailability(
            UUID authenticatedUserId
    ) {

        ResearcherProfile profile =
                researcherProfileRepository
                        .findWithAvailabilitiesByUserId(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        return toAvailabilityResponse(profile);
    }

    // ==========================================
    // UPDATE MY AVAILABILITY
    // ==========================================

    @Override
    @Transactional
    public ResearcherProfileAvailabilityResponse updateMyAvailability(
            UUID authenticatedUserId,
            ResearcherProfileAvailabilityRequest request
    ) {

        requireActiveUserForUpdate(authenticatedUserId);

        // 1. FIND AUTHENTICATED USER'S PROFILE

        ResearcherProfile profile =
                researcherProfileRepository
                        .findWithAvailabilitiesByUserId(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        // 2. VALIDATE TIMEZONE

        String timezone =
                normalizeAvailabilityTimezone(
                        request.availabilityTimezone()
                );

        // 3. VALIDATE AND SORT SLOTS

        List<ResearcherProfileAvailabilitySlotRequest> slots =
                normalizeAvailabilitySlots(request.slots());

        // 4. UPDATE TIMEZONE

        profile.setAvailabilityTimezone(timezone);

        // 5. REMOVE OLD AVAILABILITY SLOTS

        profile.getAvailabilities().clear();

        /*
         * Flush the orphan removals before inserting replacement slots.
         * This avoids conflicting with the exact-slot unique index when
         * the replacement request contains previously stored slots.
         */

        researcherProfileRepository.flush();

        // 6. ADD NEW AVAILABILITY SLOTS

        for (ResearcherProfileAvailabilitySlotRequest slot : slots) {

            ResearcherProfileAvailability availability =
                    new ResearcherProfileAvailability();

            availability.setResearcherProfile(profile);
            availability.setDayOfWeek(slot.dayOfWeek());
            availability.setStartTime(slot.startTime());
            availability.setEndTime(slot.endTime());

            profile.getAvailabilities().add(availability);
        }

        // 7. SAVE UPDATED AVAILABILITY

        ResearcherProfile updatedProfile =
                researcherProfileRepository.saveAndFlush(profile);

        return toAvailabilityResponse(updatedProfile);
    }

    // ==========================================
// UPDATE MY PROFILE VISIBILITY
// ==========================================

    @Override
    @Transactional
    public ProfileVisibilityResponse updateMyProfileVisibility(
            UUID authenticatedUserId,
            ProfileVisibilityUpdateRequest request
    ) {

        // 1. Validate request.

        if (request == null || request.visibility() == null) {
            throw ProfileFlowException.invalidProfileInput();
        }

        // 2. Lock and verify the active account before modifying its profile.
        // This uses the same users-row lock as account pseudonymization.

        requireActiveUserForUpdate(authenticatedUserId);

        // 3. Load only the authenticated user's profile.

        ResearcherProfile profile =
                researcherProfileRepository.findById(authenticatedUserId)
                        .orElseThrow(
                                ProfileFlowException::profileNotFound
                        );

        // 5. CAMPUS visibility requires a current,
        // verified Daffodil International University affiliation.

        if (request.visibility() == ProfileVisibility.CAMPUS) {

            boolean hasVerifiedDiuAffiliation =
                    affiliationRepository.existsCurrentVerifiedAffiliation(
                            authenticatedUserId,
                            DIU_INSTITUTION_CODE,
                            AffiliationVerificationStatus.VERIFIED
                    );

            if (!hasVerifiedDiuAffiliation) {

                throw new AccessDeniedException(
                        "A current, verified Daffodil International University affiliation is required for CAMPUS visibility."
                );
            }
        }

        // 6. Update visibility.

        profile.setProfileVisibility(request.visibility());

        ResearcherProfile updatedProfile =
                researcherProfileRepository.saveAndFlush(profile);

        // 7. Return minimal response.

        return new ProfileVisibilityResponse(
                updatedProfile.getProfileVisibility(),
                updatedProfile.getUpdatedAt()
        );
    }

    private User requireActiveUserForUpdate(UUID authenticatedUserId) {

        return userRepository.findByIdAndAccountStatusForUpdate(
                        authenticatedUserId,
                        AccountStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException(
                        "Only active accounts can modify researcher profile data."
                ));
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
    // NORMALIZE AVAILABILITY TIMEZONE
    // ==========================================

    private String normalizeAvailabilityTimezone(
            String suppliedTimezone
    ) {

        if (suppliedTimezone == null) {
            throw ProfileFlowException.invalidProfileInput();
        }

        String normalized = suppliedTimezone.strip();

        if (normalized.isBlank()
                || normalized.length() > 64
                || !ZoneId.getAvailableZoneIds().contains(normalized)) {

            throw ProfileFlowException.invalidProfileInput();
        }

        return normalized;
    }

    // ==========================================
    // NORMALIZE AND VALIDATE AVAILABILITY SLOTS
    // ==========================================

    private List<ResearcherProfileAvailabilitySlotRequest>
    normalizeAvailabilitySlots(
            List<ResearcherProfileAvailabilitySlotRequest> suppliedSlots
    ) {

        if (suppliedSlots == null || suppliedSlots.size() > 50) {
            throw ProfileFlowException.invalidProfileInput();
        }

        List<ResearcherProfileAvailabilitySlotRequest> normalizedSlots =
                new ArrayList<>();

        // 1. Validate individual slots.

        for (ResearcherProfileAvailabilitySlotRequest slot : suppliedSlots) {

            if (slot == null
                    || slot.dayOfWeek() == null
                    || slot.startTime() == null
                    || slot.endTime() == null
                    || !slot.startTime().isBefore(slot.endTime())) {

                throw ProfileFlowException.invalidProfileInput();
            }

            normalizedSlots.add(slot);
        }

        // 2. Sort by weekday and start time.

        normalizedSlots.sort(
                Comparator
                        .comparingInt(
                                (ResearcherProfileAvailabilitySlotRequest slot) ->
                                        slot.dayOfWeek().getValue()
                        )
                        .thenComparing(
                                ResearcherProfileAvailabilitySlotRequest::startTime
                        )
        );

        // 3. Detect all overlapping intervals.

        DayOfWeek currentDay = null;

        java.time.LocalTime latestEndTime = null;

        for (ResearcherProfileAvailabilitySlotRequest slot : normalizedSlots) {

            if (slot.dayOfWeek() != currentDay) {

                currentDay = slot.dayOfWeek();
                latestEndTime = slot.endTime();

                continue;
            }

            if (slot.startTime().isBefore(latestEndTime)) {

                throw ProfileFlowException.invalidProfileInput();
            }

            if (slot.endTime().isAfter(latestEndTime)) {
                latestEndTime = slot.endTime();
            }
        }

        return normalizedSlots;
    }

    private String normalizeAvatarUrl(String value) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.trim();
        if (normalized.length() > 1000) throw ProfileFlowException.invalidProfileInput();
        try {
            URI uri = new URI(normalized);
            String scheme = uri.getScheme();
            if (uri.getHost() == null || uri.getUserInfo() != null || scheme == null
                    || !scheme.equalsIgnoreCase("https")) {
                throw ProfileFlowException.invalidProfileInput();
            }
            return normalized;
        } catch (URISyntaxException exception) {
            throw ProfileFlowException.invalidProfileInput();
        }
    }

    // ==========================================
    // CONVERT PROFILE TO STANDARD RESPONSE
    // ==========================================

    private ResearcherProfileResponse toResponse(
            ResearcherProfile profile
    ) {

        List<String> fieldsOfInterest =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.INTEREST
                );

        List<String> workingAreas =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.WORK
                );

        List<String> skills =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.SKILL
                );

        List<String> researchGoals =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.GOAL
                );

        List<String> researchMethods =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.METHOD
                );

        List<String> researchTools =
                getNamesByCategory(
                        profile,
                        ResearchFocusCategory.TOOL
                );

        return new ResearcherProfileResponse(
                profile.getUserId(),
                profile.getUser().getUsername(),
                profile.getDisplayName(),
                profile.getBiography(),
                profile.getProfileVisibility(),
                fieldsOfInterest,
                workingAreas,
                skills,
                researchGoals,
                researchMethods,
                researchTools,
                profile.getUpdatedAt(),
                profile.getAvatarUrl()
        );
    }

    // ==========================================
    // GET FOCUS AREA NAMES BY CATEGORY
    // ==========================================

    private List<String> getNamesByCategory(
            ResearcherProfile profile,
            ResearchFocusCategory category
    ) {

        return profile.getFocusAreas()
                .stream()
                .filter(focusArea ->
                        focusArea.getCategory() == category
                )
                .map(ResearcherProfileFocusArea::getName)
                .toList();
    }

    // ==========================================
    // CONVERT PROFILE TO AVAILABILITY RESPONSE
    // ==========================================

    private ResearcherProfileAvailabilityResponse toAvailabilityResponse(
            ResearcherProfile profile
    ) {

        List<ResearcherProfileAvailabilitySlotResponse> slots =
                profile.getAvailabilities()
                        .stream()
                        .sorted(
                                Comparator
                                        .comparingInt(
                                                (ResearcherProfileAvailability availability) ->
                                                        availability.getDayOfWeek().getValue()
                                        )
                                        .thenComparing(
                                                ResearcherProfileAvailability::getStartTime
                                        )
                        )
                        .map(availability ->
                                new ResearcherProfileAvailabilitySlotResponse(
                                        availability.getDayOfWeek(),
                                        availability.getStartTime(),
                                        availability.getEndTime()
                                )
                        )
                        .toList();

        return new ResearcherProfileAvailabilityResponse(
                profile.getAvailabilityTimezone(),
                slots
        );
    }
}