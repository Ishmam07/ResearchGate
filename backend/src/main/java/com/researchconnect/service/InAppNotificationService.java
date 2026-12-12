package com.researchconnect.service;

import com.researchconnect.dto.InAppNotificationPageResponse;
import com.researchconnect.entity.User;

import java.util.UUID;

public interface InAppNotificationService {

    void createNotification(
            User recipient,
            User actor,
            String notificationType,
            String title,
            String body,
            String resourceType,
            UUID resourceId
    );

    InAppNotificationPageResponse getNotifications(UUID authenticatedUserId, int page, int size, boolean unreadOnly);

    long getUnreadCount(UUID authenticatedUserId);

    void markRead(UUID authenticatedUserId, UUID notificationId);

    int markAllRead(UUID authenticatedUserId);
}
