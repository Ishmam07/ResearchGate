package com.researchconnect.service.impl;

import com.researchconnect.enums.CollaborationEmailEventType;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationDeliveryPolicyTest {

    @Test
    void majorCollaborationEventsUseEmailAndInAppDelivery() {
        Set<CollaborationEmailEventType> emailEvents = Arrays.stream(CollaborationEmailEventType.values())
                .filter(CollaborationEmailEventType::requiresEmail)
                .collect(Collectors.toSet());

        assertTrue(emailEvents.containsAll(Set.of(
                CollaborationEmailEventType.APPLICATION_RECEIVED,
                CollaborationEmailEventType.APPLICATION_STATUS_CHANGED,
                CollaborationEmailEventType.APPLICATION_WITHDRAWN,
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_RECEIVED,
                CollaborationEmailEventType.OPPORTUNITY_INVITATION_DECIDED,
                CollaborationEmailEventType.PROJECT_INVITATION_RECEIVED,
                CollaborationEmailEventType.PROJECT_INVITATION_DECIDED,
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_ASSIGNED,
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_DECIDED,
                CollaborationEmailEventType.PROJECT_TASK_ASSIGNED,
                CollaborationEmailEventType.PROJECT_TASK_REASSIGNED,
                CollaborationEmailEventType.PROJECT_TASK_STATUS_CHANGED,
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_STATUS_CHANGED,
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_SUBMITTED,
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_REVIEWED,
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTED,
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_DISPUTE_RESOLVED,
                CollaborationEmailEventType.PROJECT_AGREEMENT_PUBLISHED,
                CollaborationEmailEventType.PROJECT_AGREEMENT_ACKNOWLEDGED,
                CollaborationEmailEventType.PROJECT_AGREEMENT_CHANGE_REQUESTED,
                CollaborationEmailEventType.PROJECT_MEMBER_REMOVED
        )));
    }

    @Test
    void routineProjectEditsAreInAppOnly() {
        Set<CollaborationEmailEventType> inAppOnlyEvents = Set.of(
                CollaborationEmailEventType.PROJECT_RESPONSIBILITY_UPDATED,
                CollaborationEmailEventType.PROJECT_TASK_UPDATED,
                CollaborationEmailEventType.PROJECT_CONTRIBUTION_UPDATED
        );

        inAppOnlyEvents.forEach(event -> assertTrue(!event.requiresEmail(), event.name()));
        assertEquals(3, inAppOnlyEvents.size());
    }
}
