package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherDiscoveryPageResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.ResearcherProfileFocusArea;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.exceptions.ProfileFlowException;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearcherProfileFocusAreaRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResearcherDiscoveryServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AffiliationRepository affiliationRepository;

    @Mock
    private ResearcherProfileRepository researcherProfileRepository;

    @Mock
    private ResearcherProfileFocusAreaRepository
            researcherProfileFocusAreaRepository;

    @InjectMocks
    private ResearcherDiscoveryServiceImpl researcherDiscoveryService;

    private UUID viewerId;

    private User viewer;

    @BeforeEach
    void setUp() {

        viewerId = UUID.randomUUID();

        viewer = new User();
        viewer.setId(viewerId);
        viewer.setAccountStatus(AccountStatus.ACTIVE);
    }

    private void stubActiveViewer() {

        when(userRepository.findById(viewerId))
                .thenReturn(Optional.of(viewer));
    }

    @Test
    void activeViewerCanDiscoverPublicResearchers() {

        stubActiveViewer();

        when(affiliationRepository.existsCurrentVerifiedAffiliation(
                viewerId,
                "DIU",
                AffiliationVerificationStatus.VERIFIED
        )).thenReturn(false);

        UUID targetId = UUID.randomUUID();

        User targetUser = new User();
        targetUser.setId(targetId);
        targetUser.setUsername("researcher01");
        targetUser.setAccountStatus(AccountStatus.ACTIVE);

        ResearcherProfile targetProfile =
                new ResearcherProfile();

        targetProfile.setUserId(targetId);
        targetProfile.setUser(targetUser);
        targetProfile.setDisplayName("AI Researcher");
        targetProfile.setBiography("Interested in machine learning.");
        targetProfile.setProfileVisibility(ProfileVisibility.PUBLIC);
        targetProfile.setUpdatedAt(
                Instant.parse("2026-11-25T10:00:00Z")
        );

        Page<ResearcherProfile> profilePage =
                new PageImpl<>(
                        List.of(targetProfile),
                        PageRequest.of(0, 20),
                        1
                );

        when(researcherProfileRepository.searchVisibleResearchers(
                eq(AccountStatus.ACTIVE),
                eq(ProfileVisibility.PUBLIC),
                eq(ProfileVisibility.CAMPUS),
                eq(false),
                eq("DIU"),
                eq(AffiliationVerificationStatus.VERIFIED),
                eq(""),
                isNull(ResearchFocusCategory.class),
                eq(""),
                eq(PageRequest.of(0, 20))
        )).thenReturn(profilePage);

        ResearcherProfileFocusArea skill =
                new ResearcherProfileFocusArea();

        skill.setResearcherProfile(targetProfile);
        skill.setCategory(ResearchFocusCategory.SKILL);
        skill.setName("Python");

        when(researcherProfileFocusAreaRepository
                .findAllForResearcherProfiles(List.of(targetId)))
                .thenReturn(List.of(skill));

        ResearcherDiscoveryPageResponse response =
                researcherDiscoveryService.searchResearchers(
                        viewerId,
                        null,
                        null,
                        null,
                        0,
                        20
                );

        assertEquals(1, response.totalElements());
        assertEquals(1, response.totalPages());
        assertEquals(0, response.page());
        assertEquals(20, response.size());
        assertTrue(response.first());
        assertTrue(response.last());

        assertEquals(1, response.content().size());

        ResearcherDiscoveryResponse researcher =
                response.content().get(0);

        assertEquals(targetId, researcher.userId());
        assertEquals("researcher01", researcher.username());
        assertEquals("AI Researcher", researcher.displayName());

        assertEquals(1, researcher.focusAreas().size());
        assertEquals(
                ResearchFocusCategory.SKILL,
                researcher.focusAreas().get(0).category()
        );
        assertEquals(
                "Python",
                researcher.focusAreas().get(0).name()
        );

        verify(affiliationRepository)
                .existsCurrentVerifiedAffiliation(
                        viewerId,
                        "DIU",
                        AffiliationVerificationStatus.VERIFIED
                );

        verify(researcherProfileFocusAreaRepository)
                .findAllForResearcherProfiles(List.of(targetId));
    }

    @Test
    void verifiedDiuViewerCanSearchCampusProfiles() {

        stubActiveViewer();

        when(affiliationRepository.existsCurrentVerifiedAffiliation(
                viewerId,
                "DIU",
                AffiliationVerificationStatus.VERIFIED
        )).thenReturn(true);

        Page<ResearcherProfile> emptyPage =
                Page.empty(PageRequest.of(0, 20));

        when(researcherProfileRepository.searchVisibleResearchers(
                eq(AccountStatus.ACTIVE),
                eq(ProfileVisibility.PUBLIC),
                eq(ProfileVisibility.CAMPUS),
                eq(true),
                eq("DIU"),
                eq(AffiliationVerificationStatus.VERIFIED),
                eq("machine"),
                eq(ResearchFocusCategory.SKILL),
                eq("Python"),
                eq(PageRequest.of(0, 20))
        )).thenReturn(emptyPage);

        ResearcherDiscoveryPageResponse response =
                researcherDiscoveryService.searchResearchers(
                        viewerId,
                        " machine ",
                        ResearchFocusCategory.SKILL,
                        " Python ",
                        0,
                        20
                );

        assertTrue(response.content().isEmpty());
        assertEquals(0, response.totalElements());
        assertEquals(0, response.totalPages());

        verify(researcherProfileRepository)
                .searchVisibleResearchers(
                        eq(AccountStatus.ACTIVE),
                        eq(ProfileVisibility.PUBLIC),
                        eq(ProfileVisibility.CAMPUS),
                        eq(true),
                        eq("DIU"),
                        eq(AffiliationVerificationStatus.VERIFIED),
                        eq("machine"),
                        eq(ResearchFocusCategory.SKILL),
                        eq("Python"),
                        eq(PageRequest.of(0, 20))
                );

        // Empty pages should not cause an additional query.

        verify(researcherProfileFocusAreaRepository, never())
                .findAllForResearcherProfiles(any());
    }

    @Test
    void suspendedViewerCannotUseDiscovery() {

        viewer.setAccountStatus(AccountStatus.SUSPENDED);
        stubActiveViewer();

        assertThrows(
                AccessDeniedException.class,
                () -> researcherDiscoveryService.searchResearchers(
                        viewerId,
                        null,
                        null,
                        null,
                        0,
                        20
                )
        );

        verify(affiliationRepository, never())
                .existsCurrentVerifiedAffiliation(
                        any(UUID.class),
                        any(String.class),
                        any(AffiliationVerificationStatus.class)
                );

        verify(researcherProfileRepository, never())
                .searchVisibleResearchers(
                        any(),
                        any(),
                        any(),
                        any(Boolean.class),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any()
                );
    }

    @Test
    void deactivatedViewerCannotUseDiscovery() {

        viewer.setAccountStatus(AccountStatus.DEACTIVATED);
        stubActiveViewer();

        assertThrows(
                AccessDeniedException.class,
                () -> researcherDiscoveryService.searchResearchers(
                        viewerId,
                        null,
                        null,
                        null,
                        0,
                        20
                )
        );

        verify(researcherProfileRepository, never())
                .searchVisibleResearchers(
                        any(),
                        any(),
                        any(),
                        any(Boolean.class),
                        any(),
                        any(),
                        any(),
                        any(),
                        any(),
                        any()
                );
    }

    @Test
    void negativePageIsRejected() {

        assertThrows(
                ProfileFlowException.class,
                () -> researcherDiscoveryService.searchResearchers(
                        viewerId,
                        null,
                        null,
                        null,
                        -1,
                        20
                )
        );

        verify(userRepository, never()).findById(any());
    }

    @Test
    void pageSizeAboveMaximumIsRejected() {

        assertThrows(
                ProfileFlowException.class,
                () -> researcherDiscoveryService.searchResearchers(
                        viewerId,
                        null,
                        null,
                        null,
                        0,
                        51
                )
        );

        verify(userRepository, never()).findById(any());
    }
}