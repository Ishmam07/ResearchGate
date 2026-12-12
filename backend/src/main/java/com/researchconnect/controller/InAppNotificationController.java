package com.researchconnect.controller;

import com.researchconnect.dto.InAppNotificationPageResponse;
import com.researchconnect.dto.NotificationUnreadCountResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.InAppNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class InAppNotificationController {

    private final InAppNotificationService notificationService;

    public InAppNotificationController(InAppNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<InAppNotificationPageResponse> getNotifications(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        return ResponseEntity.ok(notificationService.getNotifications(
                principal.getUserId(), page, size, unreadOnly
        ));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<NotificationUnreadCountResponse> getUnreadCount(
            @AuthenticationPrincipal ResearchConnectUserDetails principal
    ) {
        return ResponseEntity.ok(new NotificationUnreadCountResponse(
                notificationService.getUnreadCount(principal.getUserId())
        ));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<Void> markRead(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID notificationId
    ) {
        notificationService.markRead(principal.getUserId(), notificationId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/read-all")
    public ResponseEntity<Void> markAllRead(
            @AuthenticationPrincipal ResearchConnectUserDetails principal
    ) {
        notificationService.markAllRead(principal.getUserId());
        return ResponseEntity.noContent().build();
    }
}
