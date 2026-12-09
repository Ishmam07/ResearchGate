package com.researchconnect.service.impl;

import com.researchconnect.dto.OpportunityDiscoveryResponse;
import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.dto.SaveItemRequest;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.ResearcherProfile;
import com.researchconnect.entity.SavedItem;
import com.researchconnect.entity.User;
import com.researchconnect.enums.ResearchFocusCategory;
import com.researchconnect.enums.SavedItemType;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.SavedItemRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.OpportunityDiscoveryService;
import com.researchconnect.service.ResearcherDiscoveryService;
import com.researchconnect.service.ResearcherEndpointAccessService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SavedItemServiceImplTest {

    @Mock private SavedItemRepository savedItemRepository;
    @Mock private UserRepository userRepository;
    @Mock private OpportunityDiscoveryService opportunityDiscoveryService;
    @Mock private ResearcherDiscoveryService researcherDiscoveryService;
    @Mock private ResearchOpportunityRepository researchOpportunityRepository;
    @Mock private ResearcherProfileRepository researcherProfileRepository;
    @Mock private ResearcherEndpointAccessService researcherEndpointAccessService;
    @InjectMocks private SavedItemServiceImpl service;

    @Test
    void savesAnOpportunityOnlyAfterDiscoveryAccessIsConfirmed() {
        UUID userId = UUID.randomUUID();
        UUID opportunityId = UUID.randomUUID();
        User user = new User(); user.setId(userId);
        ResearchOpportunity managedOpportunity = new ResearchOpportunity();
        managedOpportunity.setId(opportunityId);
        User owner = new User(); owner.setId(UUID.randomUUID()); owner.setUsername("owner");
        managedOpportunity.setCreator(owner);
        OpportunityDiscoveryResponse discovery = opportunity(opportunityId);
        when(opportunityDiscoveryService.getOpportunityDetails(userId, opportunityId))
                .thenReturn(discovery, discovery);
        when(savedItemRepository.existsByUser_IdAndOpportunity_Id(userId, opportunityId)).thenReturn(false);
        when(userRepository.getReferenceById(userId)).thenReturn(user);
        when(researchOpportunityRepository.getReferenceById(opportunityId)).thenReturn(managedOpportunity);
        when(savedItemRepository.saveAndFlush(any(SavedItem.class))).thenAnswer(invocation -> {
            SavedItem item = invocation.getArgument(0); item.setId(UUID.randomUUID()); item.setCreatedAt(Instant.now()); return item;
        });

        var response = service.saveItem(userId, new SaveItemRequest(SavedItemType.OPPORTUNITY, opportunityId));

        assertEquals(SavedItemType.OPPORTUNITY, response.itemType());
        assertEquals(opportunityId, response.itemId());
        assertEquals("Campus NLP Study", response.title());
        assertTrue(response.itemAvailable());
        verify(savedItemRepository).saveAndFlush(any(SavedItem.class));
    }

    @Test
    void savesOnlyDiscoverableResearchersAndReturnsTheirPublicProfileData() {
        UUID viewerId = UUID.randomUUID();
        UUID researcherId = UUID.randomUUID();
        User viewer = new User(); viewer.setId(viewerId);
        ResearcherProfile researcher = new ResearcherProfile(); researcher.setUserId(researcherId);
        researcher.setUser(new User()); researcher.getUser().setId(researcherId);
        ResearcherDiscoveryResponse discovery = new ResearcherDiscoveryResponse(
                researcherId, "researcher02", "Researcher Two", "Public NLP profile",
                List.of(new ResearcherDiscoveryResponse.FocusArea(ResearchFocusCategory.SKILL, "Python")),
                Instant.now()
        );
        when(userRepository.getReferenceById(viewerId)).thenReturn(viewer);
        when(researcherDiscoveryService.getResearcherDetails(viewerId, researcherId))
                .thenReturn(discovery, discovery);
        when(savedItemRepository.existsByUser_IdAndResearcher_UserId(viewerId, researcherId)).thenReturn(false);
        when(researcherProfileRepository.getReferenceById(researcherId)).thenReturn(researcher);
        when(savedItemRepository.saveAndFlush(any(SavedItem.class))).thenAnswer(invocation -> {
            SavedItem item = invocation.getArgument(0); item.setId(UUID.randomUUID()); item.setCreatedAt(Instant.now()); return item;
        });

        var response = service.saveItem(viewerId, new SaveItemRequest(SavedItemType.RESEARCHER, researcherId));

        assertEquals(SavedItemType.RESEARCHER, response.itemType());
        assertEquals(researcherId, response.itemId());
        assertEquals("Researcher Two", response.title());
        assertEquals("Python", response.researcherFocusAreas().get(0).name());
        assertTrue(response.itemAvailable());
    }

    @Test
    void rejectsDuplicateSavedOpportunity() {
        UUID userId = UUID.randomUUID();
        UUID opportunityId = UUID.randomUUID();
        when(opportunityDiscoveryService.getOpportunityDetails(userId, opportunityId)).thenReturn(opportunity(opportunityId));
        when(savedItemRepository.existsByUser_IdAndOpportunity_Id(userId, opportunityId)).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.saveItem(userId, new SaveItemRequest(SavedItemType.OPPORTUNITY, opportunityId)));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(savedItemRepository, never()).saveAndFlush(any(SavedItem.class));
    }

    @Test
    void rejectsDuplicateSavedResearcher() {
        UUID viewerId = UUID.randomUUID();
        UUID researcherId = UUID.randomUUID();
        when(researcherDiscoveryService.getResearcherDetails(viewerId, researcherId)).thenReturn(
                new ResearcherDiscoveryResponse(researcherId, "person", "Person", "Bio", List.of(), Instant.now()));
        when(savedItemRepository.existsByUser_IdAndResearcher_UserId(viewerId, researcherId)).thenReturn(true);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.saveItem(viewerId, new SaveItemRequest(SavedItemType.RESEARCHER, researcherId)));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(savedItemRepository, never()).saveAndFlush(any(SavedItem.class));
    }

    @Test
    void cannotSaveOwnResearcherProfile() {
        UUID viewerId = UUID.randomUUID();
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.saveItem(viewerId, new SaveItemRequest(SavedItemType.RESEARCHER, viewerId)));
        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(researcherDiscoveryService, never()).getResearcherDetails(any(), any());
    }

    @Test
    void cannotRemoveAnotherUsersSavedItem() {
        UUID userId = UUID.randomUUID();
        UUID savedItemId = UUID.randomUUID();
        when(savedItemRepository.findByIdAndUser_Id(savedItemId, userId)).thenReturn(Optional.empty());
        assertThrows(ResponseStatusException.class, () -> service.removeSavedItem(userId, savedItemId));
        verify(savedItemRepository, never()).delete(any(SavedItem.class));
    }

    @Test
    void savedResearcherIsRenderedAsUnavailableAfterProfileBecomesPrivate() {
        UUID viewerId = UUID.randomUUID();
        UUID researcherId = UUID.randomUUID();
        UUID savedId = UUID.randomUUID();
        User user = new User(); user.setId(viewerId);
        ResearcherProfile profile = new ResearcherProfile(); profile.setUserId(researcherId);
        SavedItem item = new SavedItem(); item.setId(savedId); item.setUser(user);
        item.setItemType(SavedItemType.RESEARCHER); item.setResearcher(profile); item.setCreatedAt(Instant.now());
        when(researcherDiscoveryService.getResearcherDetails(viewerId, researcherId))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Researcher not found."));
        when(savedItemRepository.findByUser_IdOrderByCreatedAtDescIdDesc(
                org.mockito.ArgumentMatchers.eq(viewerId), any()
        )).thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1));

        var response = service.getMySavedItems(viewerId, 0, 20);
        assertEquals(1, response.totalElements());
        assertFalse(response.content().get(0).itemAvailable());
        assertEquals("No longer available", response.content().get(0).title());
        assertEquals(researcherId, response.content().get(0).itemId());
    }

    private OpportunityDiscoveryResponse opportunity(UUID id) {
        return new OpportunityDiscoveryResponse(
                id, "Campus NLP Study", "Summary", null, null, "NLP", null,
                null, null, null, null, null, null, null, null, null, Instant.now(),
                new OpportunityDiscoveryResponse.CreatorSummary("Owner", "owner"),
                List.of(), List.of()
        );
    }
}
