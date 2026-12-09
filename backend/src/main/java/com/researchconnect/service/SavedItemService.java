package com.researchconnect.service;

import com.researchconnect.dto.SaveItemRequest;
import com.researchconnect.dto.SavedItemPageResponse;
import com.researchconnect.dto.SavedItemResponse;

import java.util.UUID;

public interface SavedItemService {
    SavedItemResponse saveItem(UUID authenticatedUserId, SaveItemRequest request);
    SavedItemPageResponse getMySavedItems(UUID authenticatedUserId, int page, int size);
    void removeSavedItem(UUID authenticatedUserId, UUID savedItemId);
}
