package com.researchconnect.service.impl;

import com.researchconnect.entity.CollaborationRequestAuditEvent;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.entity.User;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.enums.OpportunityInvitationStatus;
import com.researchconnect.enums.ResearchProjectInvitationStatus;
import com.researchconnect.repository.CollaborationRequestAuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;

/**
 * Centralized append-only audit writer for all collaboration request types.
 *
 * MANDATORY propagation is deliberate: an event can only be written from
 * inside the transaction that changes the corresponding request state.
 */
@Service
public class CollaborationRequestAuditTrailService {

    private final CollaborationRequestAuditEventRepository auditEventRepository;
    private final Clock clock;

    public CollaborationRequestAuditTrailService(
            CollaborationRequestAuditEventRepository auditEventRepository,
            Clock clock
    ) {
        this.auditEventRepository = auditEventRepository;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordApplicationTransition(
            OpportunityApplication application,
            User actor,
            OpportunityApplicationStatus fromStatus,
            OpportunityApplicationStatus toStatus,
            String note
    ) {
        Objects.requireNonNull(application, "Application is required.");
        saveEvent(
                application,
                null,
                null,
                actor,
                fromStatus == null ? null : fromStatus.name(),
                Objects.requireNonNull(toStatus, "Target status is required.").name(),
                note
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordOpportunityInvitationTransition(
            OpportunityInvitation invitation,
            User actor,
            OpportunityInvitationStatus fromStatus,
            OpportunityInvitationStatus toStatus,
            String note
    ) {
        Objects.requireNonNull(invitation, "Opportunity invitation is required.");
        saveEvent(
                null,
                invitation,
                null,
                actor,
                fromStatus == null ? null : fromStatus.name(),
                Objects.requireNonNull(toStatus, "Target status is required.").name(),
                note
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordProjectInvitationTransition(
            ResearchProjectInvitation invitation,
            User actor,
            ResearchProjectInvitationStatus fromStatus,
            ResearchProjectInvitationStatus toStatus,
            String note
    ) {
        Objects.requireNonNull(invitation, "Project invitation is required.");
        saveEvent(
                null,
                null,
                invitation,
                actor,
                fromStatus == null ? null : fromStatus.name(),
                Objects.requireNonNull(toStatus, "Target status is required.").name(),
                note
        );
    }

    private void saveEvent(
            OpportunityApplication application,
            OpportunityInvitation opportunityInvitation,
            ResearchProjectInvitation projectInvitation,
            User actor,
            String fromStatus,
            String toStatus,
            String note
    ) {
        Objects.requireNonNull(actor, "Audit actor is required.");

        CollaborationRequestAuditEvent event =
                new CollaborationRequestAuditEvent();

        event.setOpportunityApplication(application);
        event.setOpportunityInvitation(opportunityInvitation);
        event.setResearchProjectInvitation(projectInvitation);
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setActor(actor);
        event.setActorUsernameSnapshot(actor.getUsername());

        String normalizedNote = note == null ? null : note.strip();
        event.setNote(
                normalizedNote == null || normalizedNote.isEmpty()
                        ? null
                        : normalizedNote
        );
        event.setOccurredAt(clock.instant());

        auditEventRepository.save(event);
    }
}
