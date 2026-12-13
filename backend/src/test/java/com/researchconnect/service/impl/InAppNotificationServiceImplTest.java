package com.researchconnect.service.impl;

import com.researchconnect.dto.InAppNotificationPageResponse;
import com.researchconnect.entity.InAppNotification;
import com.researchconnect.entity.User;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.repository.InAppNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.ArgumentCaptor;

class InAppNotificationServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-12T00:00:00Z");

    private InAppNotificationRepository repository;
    private InAppNotificationServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = mock(InAppNotificationRepository.class);
        service = new InAppNotificationServiceImpl(
                repository, Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void createNotificationPersistsBoundedPersonalNotification() {
        User recipient = user("recipient_07");
        User actor = user("actor_08");
        String longBody = "x".repeat(1300);

        service.createNotification(recipient, actor, "NEW_MESSAGE", "New message", longBody,
                "MESSAGE_CONVERSATION", UUID.randomUUID());

        ArgumentCaptor<InAppNotification> captor = ArgumentCaptor.forClass(InAppNotification.class);
        verify(repository).save(captor.capture());
        InAppNotification saved = captor.getValue();
        assertEquals(recipient, saved.getRecipient());
        assertEquals(actor, saved.getActor());
        assertEquals("NEW_MESSAGE", saved.getNotificationType());
        assertEquals(1200, saved.getBody().length());
        assertEquals("MESSAGE_CONVERSATION", saved.getResourceType());
    }

    @Test
    void createNotificationIgnoresInactiveRecipientsAndSelfEvents() {
        User inactive = user("inactive_01");
        inactive.setAccountStatus(AccountStatus.DEACTIVATED);
        service.createNotification(inactive, user("actor_01"), "NEW_MESSAGE", "title", "body", null, null);

        User sameUser = user("same_user");
        service.createNotification(sameUser, sameUser, "NEW_MESSAGE", "title", "body", null, null);

        verify(repository, never()).save(any(InAppNotification.class));
    }

    @Test
    void inboxReturnsOnlyTheRequestedUsersPageAndUnreadCount() {
        User actor = user("actor_01");
        InAppNotification notification = new InAppNotification();
        notification.setId(UUID.randomUUID());
        notification.setRecipient(user("recipient_01"));
        notification.setActor(actor);
        notification.setNotificationType("NEW_MESSAGE");
        notification.setTitle("New message");
        notification.setBody("A researcher sent you a new message.");
        notification.setCreatedAt(NOW);
        when(repository.findByRecipient_IdOrderByCreatedAtDescIdDesc(any(UUID.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notification), PageRequest.of(0, 20), 1));
        when(repository.countByRecipient_IdAndReadAtIsNull(notification.getRecipient().getId())).thenReturn(3L);

        InAppNotificationPageResponse response = service.getNotifications(
                notification.getRecipient().getId(), 0, 20, false
        );

        assertEquals(1, response.content().size());
        assertEquals(actor.getUsername(), response.content().get(0).actorUsername());
        assertFalse(response.content().get(0).read());
        assertEquals(3L, response.unreadCount());
    }

    @Test
    void markReadChangesOnlyNotificationOwnedByAuthenticatedUser() {
        UUID recipientId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        InAppNotification notification = new InAppNotification();
        notification.setId(notificationId);
        notification.setReadAt(null);
        when(repository.findByIdAndRecipient_Id(notificationId, recipientId)).thenReturn(Optional.of(notification));

        service.markRead(recipientId, notificationId);

        assertEquals(NOW, notification.getReadAt());
        verify(repository).save(notification);
    }

    @Test
    void markReadHidesNotificationsOwnedByAnotherUser() {
        UUID recipientId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        when(repository.findByIdAndRecipient_Id(notificationId, recipientId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.markRead(recipientId, notificationId));

        assertEquals(404, exception.getStatusCode().value());
        verify(repository, never()).save(any(InAppNotification.class));
    }

    @Test
    void markAllReadUsesServerClock() {
        UUID recipientId = UUID.randomUUID();
        when(repository.markAllReadByRecipient(recipientId, NOW)).thenReturn(4);

        assertEquals(4, service.markAllRead(recipientId));
        verify(repository).markAllReadByRecipient(recipientId, NOW);
    }

    @Test
    void inboxRejectsInvalidPagination() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.getNotifications(UUID.randomUUID(), 0, 51, false));
        assertEquals(400, exception.getStatusCode().value());
        assertNotNull(exception.getReason());
    }

    private User user(String username) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setUsername(username);
        user.setEmail(username + "@diu.edu.bd");
        user.setAccountStatus(AccountStatus.ACTIVE);
        return user;
    }
}
