package com.researchconnect.service.impl;

import com.researchconnect.dto.InAppNotificationPageResponse;
import com.researchconnect.dto.InAppNotificationResponse;
import com.researchconnect.entity.InAppNotification;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.InAppNotificationRepository;
import com.researchconnect.service.InAppNotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class InAppNotificationServiceImpl implements InAppNotificationService {

    private static final int MAX_PAGE_SIZE = 50;

    private final InAppNotificationRepository notificationRepository;
    private final Clock clock;

    public InAppNotificationServiceImpl(InAppNotificationRepository notificationRepository, Clock clock) {
        this.notificationRepository = notificationRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void createNotification(
            User recipient,
            User actor,
            String notificationType,
            String title,
            String body,
            String resourceType,
            UUID resourceId
    ) {
        if (recipient == null || recipient.getId() == null
                || recipient.getAccountStatus() != AccountStatus.ACTIVE) {
            return;
        }
        if (actor != null && actor.getId() != null && actor.getId().equals(recipient.getId())) {
            return;
        }
        String type = requiredText(notificationType, 50, "Notification type");
        String safeTitle = requiredText(title, 160, "Notification title");
        String safeBody = requiredText(body, 1200, "Notification body");
        String safeResourceType = optionalText(resourceType, 40);

        InAppNotification notification = new InAppNotification();
        notification.setRecipient(recipient);
        notification.setActor(actor);
        notification.setNotificationType(type);
        notification.setTitle(safeTitle);
        notification.setBody(safeBody);
        notification.setResourceType(safeResourceType);
        notification.setResourceId(resourceId);
        notificationRepository.save(notification);
    }

    @Override
    @Transactional(readOnly = true)
    public InAppNotificationPageResponse getNotifications(
            UUID authenticatedUserId, int page, int size, boolean unreadOnly
    ) {
        validatePage(page, size);
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<InAppNotification> result = unreadOnly
                ? notificationRepository.findByRecipient_IdAndReadAtIsNullOrderByCreatedAtDescIdDesc(authenticatedUserId, pageable)
                : notificationRepository.findByRecipient_IdOrderByCreatedAtDescIdDesc(authenticatedUserId, pageable);
        return new InAppNotificationPageResponse(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages(),
                result.isFirst(), result.isLast(),
                notificationRepository.countByRecipient_IdAndReadAtIsNull(authenticatedUserId)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadCount(UUID authenticatedUserId) {
        return notificationRepository.countByRecipient_IdAndReadAtIsNull(authenticatedUserId);
    }

    @Override
    @Transactional
    public void markRead(UUID authenticatedUserId, UUID notificationId) {
        InAppNotification notification = notificationRepository.findByIdAndRecipient_Id(
                notificationId, authenticatedUserId
        ).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Notification not found."
        ));
        if (notification.getReadAt() == null) {
            notification.setReadAt(clock.instant());
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional
    public int markAllRead(UUID authenticatedUserId) {
        return notificationRepository.markAllReadByRecipient(authenticatedUserId, clock.instant());
    }

    private InAppNotificationResponse toResponse(InAppNotification notification) {
        String actorUsername = notification.getActor() == null ? null : notification.getActor().getUsername();
        return new InAppNotificationResponse(
                notification.getId(), notification.getNotificationType(), notification.getTitle(),
                notification.getBody(), notification.getResourceType(), notification.getResourceId(),
                actorUsername, notification.getReadAt(), notification.getCreatedAt(),
                notification.getReadAt() != null
        );
    }

    private void validatePage(int page, int size) {
        if (page < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page index cannot be negative.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and " + MAX_PAGE_SIZE + ".");
        }
    }

    private String requiredText(String value, int maxLength, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        String normalized = value.strip();
        return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
    }

    private String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) return null;
        String normalized = value.strip();
        return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
    }
}
