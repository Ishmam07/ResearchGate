package com.researchconnect.service.impl;

import com.researchconnect.dto.DirectMessageConversationPageResponse;
import com.researchconnect.dto.DirectMessageConversationResponse;
import com.researchconnect.dto.DirectMessagePageResponse;
import com.researchconnect.dto.DirectMessageResponse;
import com.researchconnect.dto.SendDirectMessageRequest;
import com.researchconnect.entity.DirectMessage;
import com.researchconnect.entity.DirectMessageConversation;
import com.researchconnect.entity.OpportunityApplication;
import com.researchconnect.entity.ResearchProject;
import com.researchconnect.entity.ResearchProjectMember;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityApplicationStatus;
import com.researchconnect.repository.DirectMessageConversationRepository;
import com.researchconnect.repository.DirectMessageRepository;
import com.researchconnect.repository.AffiliationRepository;
import com.researchconnect.repository.UserRoleRepository;
import com.researchconnect.repository.OpportunityApplicationRepository;
import com.researchconnect.repository.ResearchProjectRepository;
import com.researchconnect.repository.ResearchProjectMemberRepository;
import com.researchconnect.repository.UserRepository;
import com.researchconnect.service.DirectMessageService;
import com.researchconnect.service.InAppNotificationService;
import com.researchconnect.events.DirectMessageSentEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;
import com.researchconnect.entity.User;

@Service
public class DirectMessageServiceImpl implements DirectMessageService {

    @Autowired
    private DirectMessageConversationRepository conversationRepository;

    @Autowired
    private DirectMessageRepository messageRepository;

    @Autowired
    private OpportunityApplicationRepository applicationRepository;

    @Autowired
    private ResearchProjectRepository projectRepository;

    @Autowired
    private ResearchProjectMemberRepository projectMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private AffiliationRepository affiliationRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private InAppNotificationService inAppNotificationService;

    @Override
    @Transactional
    public DirectMessageConversationResponse startConversation(UUID authenticatedUserId, UUID applicationId) {
        requireEligibleResearcher(authenticatedUserId, true);
        OpportunityApplication application = applicationRepository.findByIdForUpdate(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (application.getStatus() != OpportunityApplicationStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Messaging is available only after the opportunity owner accepts the application.");
        }
        UUID applicantId = application.getApplicant().getId();
        UUID ownerId = application.getOpportunity().getCreator().getId();
        if (!authenticatedUserId.equals(applicantId) && !authenticatedUserId.equals(ownerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the accepted applicant and opportunity owner can access this conversation.");
        }
        DirectMessageConversation conversation = conversationRepository.findByApplication_Id(applicationId)
                .orElseGet(() -> {
                    DirectMessageConversation created = new DirectMessageConversation();
                    created.setApplication(application);
                    created.setApplicant(application.getApplicant());
                    created.setOwner(application.getOpportunity().getCreator());
                    return conversationRepository.saveAndFlush(created);
                });
        ensureParticipant(conversation, authenticatedUserId);
        return toConversationResponse(conversation, authenticatedUserId);
    }

    /** Opens the private Project-owner/member thread for an ACTIVE membership. */
    @Override
    @Transactional
    public DirectMessageConversationResponse startProjectConversation(
            UUID authenticatedUserId, UUID projectId, UUID requestedMemberUserId) {
        requireEligibleResearcher(authenticatedUserId, true);

        // Serialize thread creation with member removal and other thread creation
        // for this Project. Removal takes the same Project row lock first.
        ResearchProject project = projectRepository.findReadableByIdForUpdate(projectId, authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        UUID ownerId = project.getOwner().getId();
        UUID memberUserId;
        if (ownerId.equals(authenticatedUserId)) {
            if (requestedMemberUserId == null || requestedMemberUserId.equals(ownerId)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A Project owner must select an active team member.");
            }
            memberUserId = requestedMemberUserId;
        } else {
            if (requestedMemberUserId != null && !requestedMemberUserId.equals(authenticatedUserId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "A team member can only open their own Project conversation with the owner.");
            }
            memberUserId = authenticatedUserId;
        }

        ResearchProjectMember membership = projectMemberRepository
                .findActiveMembershipForUpdate(projectId, memberUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Messaging requires an active Project team membership."));

        DirectMessageConversation conversation = conversationRepository
                .findByProject_IdAndApplicant_Id(projectId, memberUserId)
                .orElseGet(() -> {
                    DirectMessageConversation created = new DirectMessageConversation();
                    created.setProject(project);
                    created.setApplicant(membership.getMember());
                    created.setOwner(project.getOwner());
                    return conversationRepository.saveAndFlush(created);
                });

        requireConversationAccess(conversation, authenticatedUserId, false);
        return toConversationResponse(conversation, authenticatedUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public void assertMessagingEligible(UUID authenticatedUserId) {
        requireEligibleResearcher(authenticatedUserId, false);
    }

    @Override
    @Transactional(readOnly = true)
    public DirectMessageConversationPageResponse getMyConversations(UUID authenticatedUserId, int page, int size) {
        requireEligibleResearcher(authenticatedUserId, false);
        Page<DirectMessageConversation> result = conversationRepository.findAllForParticipant(
                authenticatedUserId, pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return new DirectMessageConversationPageResponse(
                result.getContent().stream().map(c -> toConversationResponse(c, authenticatedUserId)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public long getUnreadMessageCount(UUID authenticatedUserId) {
        requireEligibleResearcher(authenticatedUserId, false);
        return messageRepository.countUnreadForParticipant(authenticatedUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public DirectMessageConversationResponse getConversation(UUID authenticatedUserId, UUID conversationId) {
        requireEligibleResearcher(authenticatedUserId, false);
        DirectMessageConversation conversation = conversationRepository.findParticipantConversation(
                conversationId, authenticatedUserId
        ).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found."));
        requireConversationAccess(conversation, authenticatedUserId, false);
        return toConversationResponse(conversation, authenticatedUserId);
    }

    @Override
    @Transactional
    public DirectMessagePageResponse getMessages(UUID authenticatedUserId, UUID conversationId, int page, int size) {
        requireEligibleResearcher(authenticatedUserId, false);
        DirectMessageConversation conversation = conversationRepository.findParticipantConversation(conversationId, authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found."));
        requireConversationAccess(conversation, authenticatedUserId, true);
        Page<DirectMessage> result = messageRepository.findByConversation_IdOrderByCreatedAtAscIdAsc(
                conversationId, pageable(page, size, Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by(Sort.Direction.ASC, "id")))
        );
        return new DirectMessagePageResponse(
                result.getContent().stream().map(m -> toMessageResponse(m, authenticatedUserId)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(),
                result.getTotalPages(), result.isFirst(), result.isLast()
        );
    }

    @Override
    @Transactional
    public DirectMessageResponseWithConversation sendMessage(UUID authenticatedUserId, UUID conversationId,
                                                              SendDirectMessageRequest request) {
        requireEligibleResearcher(authenticatedUserId, true);
        DirectMessageConversation conversation = requireParticipantConversation(conversationId, authenticatedUserId);
        requireConversationAccess(conversation, authenticatedUserId, true);
        User recipient = conversation.getApplicant().getId().equals(authenticatedUserId)
                ? conversation.getOwner() : conversation.getApplicant();
        // Do not deliver live messages to a participant whose account, role or current DIU affiliation was revoked.
        requireEligibleResearcher(recipient.getId(), false);
        String content = request.content() == null ? "" : request.content().strip();
        if (content.isBlank() || content.length() > 5000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content must contain 1 to 5000 characters.");
        }
        DirectMessage message = new DirectMessage();
        message.setConversation(conversation);
        message.setSender(userRepository.getReferenceById(authenticatedUserId));
        message.setContent(content);
        DirectMessage saved = messageRepository.saveAndFlush(message);
        conversation.setLastMessageAt(saved.getCreatedAt() == null ? Instant.now() : saved.getCreatedAt());
        conversationRepository.save(conversation);

        UUID recipientId = recipient.getId();
        inAppNotificationService.createNotification(
                recipient,
                saved.getSender(),
                "NEW_MESSAGE",
                "New message from " + saved.getSender().getUsername(),
                saved.getSender().getUsername() + " sent you a new message.",
                "MESSAGE_CONVERSATION",
                conversation.getId()
        );
        eventPublisher.publishEvent(new DirectMessageSentEvent(
                recipientId, authenticatedUserId, conversation.getId(), preview(content)
        ));
        long recipientUnread = messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                conversationId, recipientId
        );
        long senderUnread = messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(
                conversationId, authenticatedUserId
        );
        return new DirectMessageResponseWithConversation(
                toMessageResponse(saved, authenticatedUserId), recipientUnread, recipient.getUsername(), senderUnread
        );
    }

    @Override
    @Transactional
    public void markConversationRead(UUID authenticatedUserId, UUID conversationId) {
        requireEligibleResearcher(authenticatedUserId, true);
        DirectMessageConversation conversation = requireParticipantConversation(conversationId, authenticatedUserId);
        requireConversationAccess(conversation, authenticatedUserId, true);
        messageRepository.markIncomingMessagesRead(conversationId, authenticatedUserId, Instant.now());
    }

    private void requireEligibleResearcher(UUID userId, boolean lockAccount) {
        boolean active = lockAccount
                ? userRepository.findByIdAndAccountStatusForUpdate(userId, AccountStatus.ACTIVE).isPresent()
                : userRepository.findById(userId)
                        .map(user -> user.getAccountStatus() == AccountStatus.ACTIVE)
                        .orElse(false);
        if (!active) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An active account is required to use messaging.");
        }
        if (userRoleRepository.existsByUser_IdAndRole_Code(userId, "ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator accounts cannot use researcher messaging.");
        }
        boolean researcherRole = userRoleRepository.existsByUser_IdAndRole_Code(userId, "STUDENT")
                || userRoleRepository.existsByUser_IdAndRole_Code(userId, "FACULTY");
        if (!researcherRole) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only Student and Faculty accounts can use messaging.");
        }
        if (!affiliationRepository.existsCurrentVerifiedAffiliation(
                userId, "DIU", AffiliationVerificationStatus.VERIFIED)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A current Admin-verified DIU affiliation is required to use messaging.");
        }
    }

    private DirectMessageConversation requireParticipantConversation(UUID conversationId, UUID userId) {
        return conversationRepository.findParticipantConversationForUpdate(conversationId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found."));
    }

    private void ensureParticipant(DirectMessageConversation conversation, UUID userId) {
        if (!conversation.getApplicant().getId().equals(userId) && !conversation.getOwner().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a participant in this conversation.");
        }
    }

    private void requireConversationAccess(
            DirectMessageConversation conversation, UUID authenticatedUserId, boolean lockProject) {
        if (conversation.getProject() == null) {
            requireAcceptedApplication(conversation);
            return;
        }

        UUID projectId = conversation.getProject().getId();
        ResearchProject readableProject = (lockProject
                ? projectRepository.findReadableByIdForUpdate(projectId, authenticatedUserId)
                : projectRepository.findReadableById(projectId, authenticatedUserId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Project conversation not found."));

        UUID memberUserId = conversation.getApplicant().getId();
        if (!readableProject.getOwner().getId().equals(conversation.getOwner().getId())
                || projectMemberRepository.findActiveMembership(projectId, memberUserId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Project messaging requires the current owner and an active team member.");
        }
    }

    private void requireAcceptedApplication(DirectMessageConversation conversation) {
        if (conversation.getApplication() == null
                || conversation.getApplication().getStatus() != OpportunityApplicationStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Messaging access is limited to accepted applications.");
        }
    }

    private DirectMessageConversationResponse toConversationResponse(DirectMessageConversation c, UUID viewerId) {
        boolean viewerIsApplicant = c.getApplicant().getId().equals(viewerId);
        var other = viewerIsApplicant ? c.getOwner() : c.getApplicant();
        DirectMessage last = messageRepository.findTopByConversation_IdOrderByCreatedAtDescIdDesc(c.getId()).orElse(null);
        long unread = messageRepository.countByConversation_IdAndSender_IdNotAndReadAtIsNull(c.getId(), viewerId);
        boolean projectConversation = c.getProject() != null;
        return new DirectMessageConversationResponse(
                c.getId(),
                c.getApplication() == null ? null : c.getApplication().getId(),
                c.getApplication() == null ? null : c.getApplication().getOpportunity().getId(),
                c.getApplication() == null ? null : c.getApplication().getOpportunity().getTitle(),
                other.getId(), other.getUsername(),
                last == null ? null : preview(last.getContent()), c.getLastMessageAt(), unread, c.getCreatedAt(),
                projectConversation ? "PROJECT" : "APPLICATION",
                projectConversation ? c.getProject().getId() : null,
                projectConversation ? c.getProject().getTitle() : null
        );
    }

    private DirectMessageResponse toMessageResponse(DirectMessage m, UUID viewerId) {
        return new DirectMessageResponse(
                m.getId(), m.getConversation().getId(), m.getSender().getId(),
                m.getSender().getUsername(), m.getContent(), m.getCreatedAt(),
                m.getReadAt(), m.getSender().getId().equals(viewerId)
        );
    }

    private String preview(String content) {
        return content.length() <= 160 ? content : content.substring(0, 157) + "...";
    }

    private Pageable pageable(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be non-negative and size must be between 1 and 100.");
        }
        return PageRequest.of(page, size, sort);
    }
}
