package com.researchconnect.service.impl;

import com.researchconnect.dto.AdminOpportunityModerationAuditHistoryResponse;
import com.researchconnect.dto.AdminOpportunityModerationAuditItem;
import com.researchconnect.dto.AdminOpportunityModerationItem;
import com.researchconnect.dto.AdminOpportunityModerationPageResponse;
import com.researchconnect.dto.AdminOpportunityModerationRequest;
import com.researchconnect.entity.OpportunityModerationAuditEvent;
import com.researchconnect.entity.ResearchOpportunity;
import com.researchconnect.entity.User;
import com.researchconnect.enums.OpportunityModerationAction;
import com.researchconnect.enums.OpportunityModerationStatus;
import com.researchconnect.repository.OpportunityModerationAuditEventRepository;
import com.researchconnect.repository.ResearchOpportunityRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.AdminAuthorizationService;
import com.researchconnect.service.AdminOpportunityModerationService;
import com.researchconnect.service.InAppNotificationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AdminOpportunityModerationServiceImpl implements AdminOpportunityModerationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_QUERY_LENGTH = 120;
    private static final int MIN_REASON_LENGTH = 10;
    private static final int MAX_REASON_LENGTH = 1000;

    private final ResearchOpportunityRepository opportunityRepository;
    private final OpportunityModerationAuditEventRepository auditRepository;
    private final UserRepository userRepository;
    private final AdminAuthorizationService adminAuthorizationService;
    private final InAppNotificationService inAppNotificationService;

    public AdminOpportunityModerationServiceImpl(
            ResearchOpportunityRepository opportunityRepository,
            OpportunityModerationAuditEventRepository auditRepository,
            UserRepository userRepository,
            AdminAuthorizationService adminAuthorizationService,
            InAppNotificationService inAppNotificationService
    ) {
        this.opportunityRepository = opportunityRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.adminAuthorizationService = adminAuthorizationService;
        this.inAppNotificationService = inAppNotificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminOpportunityModerationPageResponse searchOpportunities(
            UUID authenticatedAdminId,
            OpportunityModerationStatus moderationStatus,
            String query,
            int page,
            int size
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);
        validatePage(page, size);
        String normalizedQuery = normalizeQuery(query);

        Specification<ResearchOpportunity> specification = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Join<ResearchOpportunity, User> creator = root.join("creator", JoinType.INNER);
            if (moderationStatus != null) {
                predicates.add(cb.equal(root.get("moderationStatus"), moderationStatus));
            }
            if (normalizedQuery != null) {
                String escaped = normalizedQuery.toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");
                String pattern = "%" + escaped + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("title")), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("summary"), "")), pattern, '\\'),
                        cb.like(cb.lower(cb.coalesce(root.<String>get("researchArea"), "")), pattern, '\\'),
                        cb.like(cb.lower(creator.<String>get("username")), pattern, '\\')
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<ResearchOpportunity> result = opportunityRepository.findAll(
                specification,
                PageRequest.of(page, size, Sort.by(
                        Sort.Order.desc("updatedAt"),
                        Sort.Order.desc("id")
                ))
        );
        List<AdminOpportunityModerationItem> items = result.getContent().stream()
                .map(this::toItem)
                .toList();
        return new AdminOpportunityModerationPageResponse(
                items, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast()
        );
    }

    @Override
    @Transactional
    public AdminOpportunityModerationItem moderateOpportunity(
            UUID authenticatedAdminId,
            UUID opportunityId,
            AdminOpportunityModerationRequest request
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);
        if (request == null || request.action() == null) {
            throw badRequest("A moderation action is required.");
        }
        String reason = normalizeReason(request.reason());
        User actor = userRepository.findById(authenticatedAdminId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Administrator access is not permitted."
                ));

        ResearchOpportunity opportunity = opportunityRepository.findByIdForUpdate(opportunityId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "The opportunity was not found."
                ));
        OpportunityModerationStatus previous = opportunity.getModerationStatus();
        OpportunityModerationStatus next = switch (request.action()) {
            case HIDE -> {
                if (previous != OpportunityModerationStatus.VISIBLE) {
                    throw conflict("Only a visible opportunity can be hidden.");
                }
                yield OpportunityModerationStatus.HIDDEN;
            }
            case RESTORE -> {
                if (previous != OpportunityModerationStatus.HIDDEN) {
                    throw conflict("Only a hidden opportunity can be restored.");
                }
                yield OpportunityModerationStatus.VISIBLE;
            }
            case REMOVE -> {
                if (previous == OpportunityModerationStatus.REMOVED) {
                    throw conflict("The opportunity has already been removed.");
                }
                yield OpportunityModerationStatus.REMOVED;
            }
        };

        opportunity.setModerationStatus(next);
        if (next == OpportunityModerationStatus.VISIBLE) {
            opportunity.setModeratedAt(null);
            opportunity.setModeratedBy(null);
        } else {
            opportunity.setModeratedAt(Instant.now());
            opportunity.setModeratedBy(actor);
        }
        ResearchOpportunity saved = opportunityRepository.saveAndFlush(opportunity);

        OpportunityModerationAuditEvent event = new OpportunityModerationAuditEvent();
        event.setOpportunity(saved);
        event.setAction(request.action());
        event.setFromStatus(previous);
        event.setToStatus(next);
        event.setActor(actor);
        event.setActorUsernameSnapshot(actor.getUsername());
        event.setReason(reason);
        event.setOccurredAt(Instant.now());
        auditRepository.save(event);

        // Moderation decisions are communicated to the owner in-app only.
        // This deliberately does not enqueue a collaboration email event.
        notifyOpportunityOwner(saved, actor, request.action(), reason);

        return toItem(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AdminOpportunityModerationAuditHistoryResponse getAuditHistory(
            UUID authenticatedAdminId,
            UUID opportunityId,
            int page,
            int size
    ) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);
        validatePage(page, size);
        if (!opportunityRepository.existsById(opportunityId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The opportunity was not found.");
        }
        Page<OpportunityModerationAuditEvent> result = auditRepository
                .findAllByOpportunity_IdOrderByOccurredAtDescIdDesc(
                        opportunityId, PageRequest.of(page, size)
                );
        List<AdminOpportunityModerationAuditItem> items = result.getContent().stream()
                .map(this::toAuditItem)
                .toList();
        return new AdminOpportunityModerationAuditHistoryResponse(
                items, result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast()
        );
    }


    private void notifyOpportunityOwner(
            ResearchOpportunity opportunity,
            User actor,
            OpportunityModerationAction action,
            String reason
    ) {
        String actionWord = switch (action) {
            case HIDE -> "hidden";
            case RESTORE -> "restored";
            case REMOVE -> "removed";
        };
        String notificationType = switch (action) {
            case HIDE -> "OPPORTUNITY_MODERATION_HIDDEN";
            case RESTORE -> "OPPORTUNITY_MODERATION_RESTORED";
            case REMOVE -> "OPPORTUNITY_MODERATION_REMOVED";
        };
        String opportunityTitle = opportunity.getTitle();
        if (opportunityTitle.length() > 120) {
            opportunityTitle = opportunityTitle.substring(0, 117) + "...";
        }
        String title = "Opportunity " + actionWord + ": " + opportunityTitle;
        String body = "Reason: " + reason;
        inAppNotificationService.createNotification(
                opportunity.getCreator(), actor, notificationType, title, body,
                "OPPORTUNITY", opportunity.getId()
        );
    }

    private AdminOpportunityModerationItem toItem(ResearchOpportunity opportunity) {
        User moderator = opportunity.getModeratedBy();
        return new AdminOpportunityModerationItem(
                opportunity.getId(), opportunity.getTitle(), opportunity.getSummary(),
                opportunity.getResearchArea(), opportunity.getCreator().getId(),
                opportunity.getCreator().getUsername(), opportunity.getStatus(),
                opportunity.getVisibility(), opportunity.getConfidentialityLevel(),
                opportunity.getModerationStatus(), opportunity.getPublishedAt(),
                opportunity.getCreatedAt(), opportunity.getUpdatedAt(),
                opportunity.getModeratedAt(), moderator == null ? null : moderator.getId(),
                moderator == null ? null : moderator.getUsername(), opportunity.getVersion()
        );
    }

    private AdminOpportunityModerationAuditItem toAuditItem(OpportunityModerationAuditEvent event) {
        return new AdminOpportunityModerationAuditItem(
                event.getId(), event.getOpportunity().getId(), event.getAction(),
                event.getFromStatus(), event.getToStatus(), event.getActor().getId(),
                event.getActorUsernameSnapshot(), event.getReason(), event.getOccurredAt()
        );
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest("Page must be non-negative and size must be between 1 and 100.");
        }
    }

    private String normalizeQuery(String query) {
        if (query == null) return null;
        String normalized = query.strip();
        if (normalized.isEmpty()) return null;
        if (normalized.length() > MAX_QUERY_LENGTH || containsControlCharacter(normalized)) {
            throw badRequest("The opportunity search query must be at most 120 characters and contain no control characters.");
        }
        return normalized;
    }

    private String normalizeReason(String reason) {
        if (reason == null) throw badRequest("A moderation reason is required.");
        String normalized = reason.strip();
        if (normalized.length() < MIN_REASON_LENGTH || normalized.length() > MAX_REASON_LENGTH
                || containsDisallowedControlCharacter(normalized)) {
            throw badRequest("The moderation reason must contain 10 to 1000 characters and no control characters.");
        }
        return normalized;
    }

    private boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(Character::isISOControl);
    }

    private boolean containsDisallowedControlCharacter(String value) {
        return value.chars().anyMatch(character -> Character.isISOControl(character)
                && character != '\n' && character != '\r' && character != '\t');
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
