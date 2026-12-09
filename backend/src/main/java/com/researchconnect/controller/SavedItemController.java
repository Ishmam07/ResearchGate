package com.researchconnect.controller;

import com.researchconnect.dto.SaveItemRequest;
import com.researchconnect.dto.SavedItemPageResponse;
import com.researchconnect.dto.SavedItemResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.SavedItemService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/saved-items")
public class SavedItemController {

    private final SavedItemService savedItemService;

    public SavedItemController(SavedItemService savedItemService) {
        this.savedItemService = savedItemService;
    }

    @PostMapping
    public ResponseEntity<SavedItemResponse> saveItem(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @Valid @RequestBody SaveItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                savedItemService.saveItem(principal.getUserId(), request)
        );
    }

    @GetMapping
    public ResponseEntity<SavedItemPageResponse> getSavedItems(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(savedItemService.getMySavedItems(principal.getUserId(), page, size));
    }

    @DeleteMapping("/{savedItemId}")
    public ResponseEntity<Void> removeSavedItem(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID savedItemId) {
        savedItemService.removeSavedItem(principal.getUserId(), savedItemId);
        return ResponseEntity.noContent().build();
    }
}
