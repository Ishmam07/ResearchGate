
package com.researchconnect.service.impl;

import com.researchconnect.dto.ResearcherDiscoveryResponse;
import com.researchconnect.dto.SaveItemRequest;
import com.researchconnect.dto.SavedItemPageResponse;
import com.researchconnect.dto.SavedItemResponse;
import com.researchconnect.entity.SavedItem;
import com.researchconnect.enums.SavedItemType;
import com.researchconnect.repository.ResearcherProfileRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.SavedItemRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.OpportunityDiscoveryService;
import com.researchconnect.service.ResearcherDiscoveryService;
import com.researchconnect.service.ResearcherEndpointAccessService;
import com.researchconnect.service.SavedItemService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class SavedItemServiceImpl implements SavedItemService {

    private static final int MAX_PAGE_SIZE = 50;

    private final SavedItemRepository savedItemRepository;
    private final UserRepository userRepository;
    private final ResearchOpportunityRepository researchOpportunityRepository;
    private final ResearcherProfileRepository researcherProfileRepository;
    private final OpportunityDiscoveryService opportunityDiscoveryService;
    private final ResearcherDiscoveryService researcherDiscoveryService;
    private final ResearcherEndpointAccessService researcherEndpointAccessService;

    public SavedItemServiceImpl(
            SavedItemRepository savedItemRepository,
            UserRepository userRepository,
            ResearchOpportunityRepository researchOpportunityRepository,
            ResearcherProfileRepository researcherProfileRepository,
            OpportunityDiscoveryService opportunityDiscoveryService,
            ResearcherDiscoveryService researcherDiscoveryService,
            ResearcherEndpointAccessService researcherEndpointAccessService
    ) {
        this.savedItemRepository = savedItemRepository;
        this.userRepository = userRepository;
        this.researchOpportunityRepository = researchOpportunityRepository;
        this.researcherProfileRepository = researcherProfileRepository;
        this.opportunityDiscoveryService = opportunityDiscoveryService;
        this.researcherDiscoveryService = researcherDiscoveryService;
        this.researcherEndpointAccessService = researcherEndpointAccessService;
    }

    @Override
    @Transactional
    public SavedItemResponse saveItem(
            UUID authenticatedUserId,
            SaveItemRequest request
    ) {
        researcherEndpointAccessService.requireActiveResearcher(
                authenticatedUserId,
                true
        );

        if (request == null
                || request.itemType() == null
                || request.itemId() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Saved item type and ID are required."
            );
        }

        SavedItem item = new SavedItem();
        item.setUser(userRepository.getReferenceById(authenticatedUserId));
        item.setItemType(request.itemType());

        switch (request.itemType()) {
            case OPPORTUNITY -> saveOpportunityReference(
                    authenticatedUserId,
                    request.itemId(),
                    item
            );

            case RESEARCHER -> saveResearcherReference(
                    authenticatedUserId,
                    request.itemId(),
                    item
            );
        }

        /*
         * The database unique constraints remain the final protection
         * against concurrent duplicate save requests.
         *
         * DataIntegrityViolationException is intentionally allowed to
         * reach GlobalExceptionHandler, which maps database conflicts
         * to HTTP 409.
         */
        SavedItem saved = savedItemRepository.saveAndFlush(item);

        return toResponse(saved, authenticatedUserId);
    }

    private void saveOpportunityReference(
            UUID authenticatedUserId,
            UUID opportunityId,
            SavedItem item
    ) {
        var opportunity =
                opportunityDiscoveryService.getOpportunityDetails(
                        authenticatedUserId,
                        opportunityId
                );

        if (savedItemRepository.existsByUser_IdAndOpportunity_Id(
                authenticatedUserId,
                opportunityId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This opportunity is already saved."
            );
        }

        item.setOpportunity(
                researchOpportunityRepository.getReferenceById(
                        opportunity.id()
                )
        );
    }

    private void saveResearcherReference(
            UUID authenticatedUserId,
            UUID researcherId,
            SavedItem item
    ) {
        if (authenticatedUserId.equals(researcherId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You cannot save your own researcher profile."
            );
        }

        researcherDiscoveryService.getResearcherDetails(
                authenticatedUserId,
                researcherId
        );

        if (savedItemRepository.existsByUser_IdAndResearcher_UserId(
                authenticatedUserId,
                researcherId
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This researcher is already saved."
            );
        }

        item.setResearcher(
                researcherProfileRepository.getReferenceById(researcherId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public SavedItemPageResponse getMySavedItems(
            UUID authenticatedUserId,
            int page,
            int size
    ) {
        researcherEndpointAccessService.requireActiveResearcher(
                authenticatedUserId,
                false
        );

        Pageable pageable = pageable(page, size);

        Page<SavedItem> result =
                savedItemRepository.findByUser_IdOrderByCreatedAtDescIdDesc(
                        authenticatedUserId,
                        pageable
                );

        return new SavedItemPageResponse(
                result.getContent()
                        .stream()
                        .map(item -> toResponse(item, authenticatedUserId))
                        .toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }

    @Override
    @Transactional
    public void removeSavedItem(
            UUID authenticatedUserId,
            UUID savedItemId
    ) {
        researcherEndpointAccessService.requireActiveResearcher(
                authenticatedUserId,
                true
        );

        SavedItem item = savedItemRepository
                .findByIdAndUser_Id(savedItemId, authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Saved item not found."
                ));

        savedItemRepository.delete(item);
    }

    private SavedItemResponse toResponse(
            SavedItem item,
            UUID viewerId
    ) {
        if (item.getItemType() == SavedItemType.OPPORTUNITY) {
            UUID opportunityId = item.getOpportunity().getId();

            try {
                /*
                 * Revalidate current Opportunity visibility.
                 * A previously saved Opportunity may no longer be visible.
                 */
                var visible =
                        opportunityDiscoveryService.getOpportunityDetails(
                                viewerId,
                                opportunityId
                        );

                return new SavedItemResponse(
                        item.getId(),
                        SavedItemType.OPPORTUNITY,
                        opportunityId,
                        visible.title(),
                        visible.summary(),
                        visible.researchArea(),
                        item.getOpportunity().getCreator().getId(),
                        visible.creator().username(),
                        List.of(),
                        true,
                        item.getCreatedAt()
                );

            } catch (ResponseStatusException exception) {
                if (!isNotFound(exception)) {
                    throw exception;
                }

                return unavailable(
                        item.getId(),
                        SavedItemType.OPPORTUNITY,
                        opportunityId,
                        item.getCreatedAt()
                );
            }
        }

        UUID researcherId = item.getResearcher().getUserId();

        try {
            /*
             * Revalidate researcher visibility on every saved-list read.
             * Private or inaccessible profile details must never leak.
             */
            ResearcherDiscoveryResponse visible =
                    researcherDiscoveryService.getResearcherDetails(
                            viewerId,
                            researcherId
                    );

            return new SavedItemResponse(
                    item.getId(),
                    SavedItemType.RESEARCHER,
                    researcherId,
                    visible.displayName(),
                    visible.biography(),
                    visible.username(),
                    researcherId,
                    visible.username(),
                    visible.focusAreas(),
                    true,
                    item.getCreatedAt()
            );

        } catch (ResponseStatusException exception) {
            if (!isNotFound(exception)) {
                throw exception;
            }

            return unavailable(
                    item.getId(),
                    SavedItemType.RESEARCHER,
                    researcherId,
                    item.getCreatedAt()
            );
        }
    }

    private boolean isNotFound(ResponseStatusException exception) {
        return exception.getStatusCode().value()
                == HttpStatus.NOT_FOUND.value();
    }

    private SavedItemResponse unavailable(
            UUID savedItemId,
            SavedItemType type,
            UUID itemId,
            Instant savedAt
    ) {
        return new SavedItemResponse(
                savedItemId,
                type,
                itemId,
                "No longer available",
                "This item is no longer visible or available.",
                null,
                null,
                null,
                List.of(),
                false,
                savedAt
        );
    }

    private Pageable pageable(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 50."
            );
        }

        Sort sort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        return PageRequest.of(page, size, sort);
    }
}
