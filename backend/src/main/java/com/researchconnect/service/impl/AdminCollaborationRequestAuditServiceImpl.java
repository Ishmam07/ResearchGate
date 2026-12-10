package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminCollaborationRequestAuditHistoryResponse;
import com.researchconnect.dto.AdminCollaborationRequestAuditItem;
import com.researchconnect.entity.CollaborationRequestAuditEvent;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.OpportunityInvitation;
import com.researchconnect.entity.ResearchProjectInvitation;
import com.researchconnect.enums.CollaborationRequestAuditRequestType;
import com.researchconnect.repository.CollaborationRequestAuditEventRepository;
import com.researchconnect.service.AdminAuthorizationService;
import com.researchconnect.service.AdminCollaborationRequestAuditService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AdminCollaborationRequestAuditServiceImpl
        implements AdminCollaborationRequestAuditService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_ACTOR_USERNAME_LENGTH = 32;

    private final CollaborationRequestAuditEventRepository auditEventRepository;
    private final AdminAuthorizationService adminAuthorizationService;

    public AdminCollaborationRequestAuditServiceImpl(
            CollaborationRequestAuditEventRepository auditEventRepository,
            AdminAuthorizationService adminAuthorizationService
    ) {
        this.auditEventRepository = auditEventRepository;
        this.adminAuthorizationService = adminAuthorizationService;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminCollaborationRequestAuditHistoryResponse searchAuditHistory(
            UUID authenticatedAdminId,
            CollaborationRequestAuditRequestType requestType,
            UUID requestId,
            UUID actorUserId,
            String actorUsername,
            Instant occurredFrom,
            Instant occurredTo,
            int page,
            int size
    ) {
        // Re-check the current database role and account state; do not rely only
        // on roles cached in an already-authenticated HTTP session.
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must be non-negative and size must be between 1 and 100."
            );
        }

        if (occurredFrom != null && occurredTo != null
                && occurredFrom.isAfter(occurredTo)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The audit start time must not be after the end time."
            );
        }

        String normalizedActorUsername = normalizeActorUsername(actorUsername);

        Specification<CollaborationRequestAuditEvent> specification =
                buildAuditHistorySpecification(
                        requestType,
                        requestId,
                        actorUserId,
                        normalizedActorUsername,
                        occurredFrom,
                        occurredTo
                );

        Page<CollaborationRequestAuditEvent> auditPage = auditEventRepository.findAll(
                specification,
                PageRequest.of(
                        page,
                        size,
                        Sort.by(
                                Sort.Order.desc("occurredAt"),
                                Sort.Order.desc("id")
                        )
                )
        );

        List<AdminCollaborationRequestAuditItem> items = auditPage.getContent()
                .stream()
                .map(this::toItem)
                .toList();

        return new AdminCollaborationRequestAuditHistoryResponse(
                items,
                auditPage.getNumber(),
                auditPage.getSize(),
                auditPage.getTotalElements(),
                auditPage.getTotalPages(),
                auditPage.isFirst(),
                auditPage.isLast()
        );
    }

    private Specification<CollaborationRequestAuditEvent> buildAuditHistorySpecification(
            CollaborationRequestAuditRequestType requestType,
            UUID requestId,
            UUID actorUserId,
            String actorUsername,
            Instant occurredFrom,
            Instant occurredTo
    ) {
        return (root, query, criteriaBuilder) -> {
            // Always use LEFT joins because an audit event references exactly one
            // of these three request types. INNER joins would exclude other types.
            Join<CollaborationRequestAuditEvent, OpportunityApplication> application =
                    root.join("opportunityApplication", JoinType.LEFT);
            Join<CollaborationRequestAuditEvent, OpportunityInvitation> opportunityInvitation =
                    root.join("opportunityInvitation", JoinType.LEFT);
            Join<CollaborationRequestAuditEvent, ResearchProjectInvitation> projectInvitation =
                    root.join("researchProjectInvitation", JoinType.LEFT);

            List<Predicate> predicates = new ArrayList<>();

            if (requestType != null) {
                predicates.add(switch (requestType) {
                    case OPPORTUNITY_APPLICATION -> criteriaBuilder.isNotNull(application.get("id"));
                    case OPPORTUNITY_INVITATION -> criteriaBuilder.isNotNull(opportunityInvitation.get("id"));
                    case RESEARCH_PROJECT_INVITATION -> criteriaBuilder.isNotNull(projectInvitation.get("id"));
                });
            }

            if (requestId != null) {
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.equal(application.get("id"), requestId),
                        criteriaBuilder.equal(opportunityInvitation.get("id"), requestId),
                        criteriaBuilder.equal(projectInvitation.get("id"), requestId)
                ));
            }

            if (actorUserId != null) {
                predicates.add(criteriaBuilder.equal(root.get("actor").get("id"), actorUserId));
            }

            if (actorUsername != null) {
                String escapedUsername = actorUsername.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.<String>get("actorUsernameSnapshot")),
                        "%" + escapedUsername + "%",
                        '\\'
                ));
            }

            if (occurredFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(
                        root.<Instant>get("occurredAt"), occurredFrom
                ));
            }

            if (occurredTo != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(
                        root.<Instant>get("occurredAt"), occurredTo
                ));
            }

            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String normalizeActorUsername(String actorUsername) {
        if (actorUsername == null) {
            return null;
        }

        String normalized = actorUsername.strip();
        if (normalized.isEmpty()) {
            return null;
        }

        if (normalized.length() > MAX_ACTOR_USERNAME_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Actor username filter must not exceed 32 characters."
            );
        }

        return normalized;
    }

    private AdminCollaborationRequestAuditItem toItem(
            CollaborationRequestAuditEvent event
    ) {
        CollaborationRequestAuditRequestType requestType;
        UUID requestId;

        if (event.getOpportunityApplication() != null) {
            requestType = CollaborationRequestAuditRequestType.OPPORTUNITY_APPLICATION;
            requestId = event.getOpportunityApplication().getId();
        } else if (event.getOpportunityInvitation() != null) {
            requestType = CollaborationRequestAuditRequestType.OPPORTUNITY_INVITATION;
            requestId = event.getOpportunityInvitation().getId();
        } else {
            requestType = CollaborationRequestAuditRequestType.RESEARCH_PROJECT_INVITATION;
            requestId = event.getResearchProjectInvitation().getId();
        }

        return new AdminCollaborationRequestAuditItem(
                event.getId(),
                requestType,
                requestId,
                event.getFromStatus(),
                event.getToStatus(),
                event.getActor().getId(),
                event.getActorUsernameSnapshot(),
                event.getNote(),
                event.getOccurredAt()
        );
    }
}
