package com.researchconnect.service.impl;

import com.researchconnect.dto.ProfileVisibilityResponse;
import com.researchconnect.dto.ProfileVisibilityUpdateRequest;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.ProfileVisibility;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResearcherProfileVisibilityServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResearcherProfileRepository researcherProfileRepository;

    @Mock
    private AffiliationRepository affiliationRepository;

    @InjectMocks
    private ResearcherProfileServiceImpl researcherProfileService;

    private UUID userId;

    private User user;

    private ResearcherProfile profile;

    @BeforeEach
    void setUp() {

        userId = UUID.randomUUID();

        user = new User();
        user.setId(userId);
        user.setAccountStatus(AccountStatus.ACTIVE);

        profile = new ResearcherProfile();
        profile.setUserId(userId);
        profile.setProfileVisibility(ProfileVisibility.PRIVATE);

    }

    // The service now loads only ACTIVE accounts through a locked query.
    // Stub it only in scenarios expected to pass the account-status guard.
    private void stubActiveUserLookup() {

        when(userRepository.findByIdAndAccountStatusForUpdate(
                userId,
                AccountStatus.ACTIVE
        )).thenReturn(Optional.of(user));
    }

    // Configure profile loading only when a scenario needs it.

    private void stubProfileLookup() {

        when(researcherProfileRepository.findById(userId))
                .thenReturn(Optional.of(profile));
    }

    // Configure saving only for successful visibility updates.

    private void stubProfileSave() {

        when(researcherProfileRepository.saveAndFlush(
                any(ResearcherProfile.class)
        )).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void activeUserCanSetPrivateVisibility() {

        stubActiveUserLookup();
        stubProfileLookup();
        stubProfileSave();

        ProfileVisibilityResponse response =
                researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.PRIVATE
                        )
                );

        assertEquals(
                ProfileVisibility.PRIVATE,
                response.visibility()
        );

        verify(researcherProfileRepository)
                .saveAndFlush(profile);

        verify(affiliationRepository, never())
                .existsCurrentVerifiedAffiliation(
                        any(UUID.class),
                        any(String.class),
                        any(AffiliationVerificationStatus.class)
                );
    }

    @Test
    void activeUserCanSetPublicVisibilityWithoutAffiliation() {

        stubActiveUserLookup();
        stubProfileLookup();
        stubProfileSave();

        ProfileVisibilityResponse response =
                researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.PUBLIC
                        )
                );

        assertEquals(
                ProfileVisibility.PUBLIC,
                response.visibility()
        );

        verify(researcherProfileRepository)
                .saveAndFlush(profile);
    }

    @Test
    void activeUserCanSetCampusVisibilityWithVerifiedDiuAffiliation() {

        stubActiveUserLookup();
        stubProfileLookup();
        stubProfileSave();

        when(affiliationRepository.existsCurrentVerifiedAffiliation(
                userId,
                "DIU",
                AffiliationVerificationStatus.VERIFIED
        )).thenReturn(true);

        ProfileVisibilityResponse response =
                researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.CAMPUS
                        )
                );

        assertEquals(
                ProfileVisibility.CAMPUS,
                response.visibility()
        );

        verify(affiliationRepository)
                .existsCurrentVerifiedAffiliation(
                        userId,
                        "DIU",
                        AffiliationVerificationStatus.VERIFIED
                );

        verify(researcherProfileRepository)
                .saveAndFlush(profile);
    }

    @Test
    void activeUserCannotSetCampusVisibilityWithoutVerifiedAffiliation() {

        stubActiveUserLookup();
        stubProfileLookup();

        when(affiliationRepository.existsCurrentVerifiedAffiliation(
                userId,
                "DIU",
                AffiliationVerificationStatus.VERIFIED
        )).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.CAMPUS
                        )
                )
        );

        verify(researcherProfileRepository, never())
                .saveAndFlush(any(ResearcherProfile.class));
    }

    @Test
    void suspendedAccountCannotChangeVisibility() {

        user.setAccountStatus(AccountStatus.SUSPENDED);

        assertThrows(
                AccessDeniedException.class,
                () -> researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.PUBLIC
                        )
                )
        );

        verify(researcherProfileRepository, never())
                .saveAndFlush(any(ResearcherProfile.class));
    }

    @Test
    void deactivatedAccountCannotChangeVisibility() {

        user.setAccountStatus(AccountStatus.DEACTIVATED);

        assertThrows(
                AccessDeniedException.class,
                () -> researcherProfileService.updateMyProfileVisibility(
                        userId,
                        new ProfileVisibilityUpdateRequest(
                                ProfileVisibility.PUBLIC
                        )
                )
        );

        verify(researcherProfileRepository, never())
                .saveAndFlush(any(ResearcherProfile.class));
    }
}