package com.researchconnect.controller;

import com.researchconnect.dto.DirectMessageConversationPageResponse;
import com.researchconnect.dto.DirectMessageConversationResponse;
import com.researchconnect.dto.DirectMessagePageResponse;
import com.researchconnect.dto.DirectMessageUnreadCountResponse;
import com.researchconnect.dto.DirectMessageResponse;
import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.dto.StartMessageConversationRequest;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.DirectMessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/messages")
public class DirectMessageController {

    private final DirectMessageService directMessageService;

    public DirectMessageController(DirectMessageService directMessageService) {
        this.directMessageService = directMessageService;
    }

    @PostMapping("/conversations")
    public ResponseEntity<DirectMessageConversationResponse> startConversation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @Valid @RequestBody StartMessageConversationRequest request) {
        DirectMessageConversationResponse conversation = request.applicationId() != null
                ? directMessageService.startConversation(principal.getUserId(), request.applicationId())
                : directMessageService.startProjectConversation(
                        principal.getUserId(), request.projectId(), request.memberUserId()
                );
        return ResponseEntity.status(HttpStatus.CREATED).body(conversation);
    }

    @GetMapping("/unread-count")
    public ResponseEntity<DirectMessageUnreadCountResponse> getUnreadCount(
            @AuthenticationPrincipal ResearchConnectUserDetails principal) {
        return ResponseEntity.ok(new DirectMessageUnreadCountResponse(
                directMessageService.getUnreadMessageCount(principal.getUserId())
        ));
    }

    @GetMapping("/conversations")
    public ResponseEntity<DirectMessageConversationPageResponse> getConversations(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(directMessageService.getMyConversations(principal.getUserId(), page, size));
    }

    @GetMapping("/conversations/{conversationId}")
    public ResponseEntity<DirectMessageConversationResponse> getConversation(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID conversationId) {
        return ResponseEntity.ok(directMessageService.getConversation(principal.getUserId(), conversationId));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<DirectMessagePageResponse> getMessages(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(directMessageService.getMessages(principal.getUserId(), conversationId, page, size));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    public ResponseEntity<DirectMessageResponse> sendMessage(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID conversationId,
            @Valid @RequestBody SendDirectMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                directMessageService.sendMessage(principal.getUserId(), conversationId, request).message()
        );
    }

    @PatchMapping("/conversations/{conversationId}/read")
    public ResponseEntity<Void> markRead(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID conversationId) {
        directMessageService.markConversationRead(principal.getUserId(), conversationId);
        return ResponseEntity.noContent().build();
    }
}
