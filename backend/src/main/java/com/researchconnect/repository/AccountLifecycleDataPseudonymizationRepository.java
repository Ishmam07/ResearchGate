package com.researchconnect.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Executes narrowly scoped SQL updates for account pseudonymization.
 *
 * This repository deliberately preserves verification and affiliation history
 * while removing direct identity data and invalidating email-based artifacts.
 * Every method joins the caller's account-lifecycle transaction.
 */
@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class AccountLifecycleDataPseudonymizationRepository {

    private static final String REDACTED_VERIFICATION_REASON =
            "Verification decision details redacted after account pseudonymization.";

    private static final String REDACTED_NOTIFICATION_REASON =
            "Notification content redacted after account pseudonymization.";

    private static final String REDACTED_LIFECYCLE_REASON =
            "Administrative reason redacted after account pseudonymization.";

    private static final String PENDING_NOTIFICATION_CANCELLED_REASON =
            "Recipient account was pseudonymized before notification delivery.";

    private final JdbcTemplate jdbcTemplate;

    public AccountLifecycleDataPseudonymizationRepository(
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Redacts Project invitations, cancels pending requests and revokes memberships owned by or assigned to a pseudonymized user. */
    public void pseudonymizeProjectInvitationsAndMemberships(UUID targetUserId) {
        jdbcTemplate.update(
                """
                UPDATE research_project_invitations
                SET invitation_message = CASE
                        WHEN invitation_message IS NOT NULL
                            THEN 'Project invitation content redacted after account pseudonymization.'
                        ELSE NULL
                    END,
                    status = CASE WHEN status = 'PENDING' THEN 'CANCELLED' ELSE status END,
                    responded_at = CASE WHEN status = 'PENDING' THEN CURRENT_TIMESTAMP ELSE responded_at END,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE inviter_user_id = ? OR invitee_user_id = ?
                """,
                targetUserId, targetUserId
        );

        jdbcTemplate.update(
                """
                UPDATE research_project_members
                SET status = 'REMOVED',
                    removed_at = CURRENT_TIMESTAMP,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE status = 'ACTIVE'
                  AND (
                        member_user_id = ?
                        OR project_id IN (
                            SELECT project.id
                            FROM research_projects project
                            WHERE project.owner_user_id = ?
                        )
                  )
                """,
                targetUserId, targetUserId
        );
    }

    /** Returns the current profile display name so it is not copied into a permanent deletion reason. */
    public String findResearcherDisplayName(UUID targetUserId) {
        List<String> displayNames = jdbcTemplate.queryForList(
                "SELECT display_name FROM researcher_profiles WHERE user_id = ?",
                String.class,
                targetUserId
        );
        return displayNames.isEmpty() ? null : displayNames.get(0);
    }

    /** Returns existing OTP challenge IDs for account-specific rate-limit cleanup. */
    public List<UUID> findEmailOtpChallengeIds(String email) {
        return jdbcTemplate.query(
                "SELECT id FROM email_otp_challenges WHERE email = ? ORDER BY id ASC",
                (resultSet, rowNumber) -> resultSet.getObject(1, UUID.class),
                email
        );
    }

    /**
     * Revokes unconsumed signup and password-reset tokens that were issued
     * against the account's OTP challenges. The caller passes the reserved
     * pseudonym email after challenge rows have been superseded/locked, so a
     * concurrent OTP verification cannot create a fresh token after revocation.
     */
    public void revokeEmailBasedAuthenticationTokens(String pseudonymEmail) {

        jdbcTemplate.update(
                """
                UPDATE signup_tokens token
                SET revoked_at = GREATEST(CURRENT_TIMESTAMP, token.issued_at)
                WHERE token.consumed_at IS NULL
                  AND token.revoked_at IS NULL
                  AND token.challenge_id IN (
                      SELECT challenge.id
                      FROM email_otp_challenges challenge
                      WHERE challenge.email = ?
                  )
                """,
                pseudonymEmail
        );

        jdbcTemplate.update(
                """
                UPDATE password_reset_tokens token
                SET revoked_at = GREATEST(CURRENT_TIMESTAMP, token.issued_at)
                WHERE token.consumed_at IS NULL
                  AND token.revoked_at IS NULL
                  AND token.challenge_id IN (
                      SELECT challenge.id
                      FROM email_otp_challenges challenge
                      WHERE challenge.email = ?
                  )
                """,
                pseudonymEmail
        );
    }

    /**
     * Closes active OTP challenges and replaces the former email address in
     * the retained challenge history with the non-deliverable pseudonym.
     */
    public void pseudonymizeEmailOtpChallengeHistory(
            String formerEmail,
            String pseudonymEmail
    ) {

        jdbcTemplate.update(
                """
                UPDATE email_otp_challenges
                SET otp_verifier = decode(repeat('00', 32), 'hex'),
                    status = CASE
                        WHEN status IN ('PENDING', 'VERIFIED')
                            THEN 'SUPERSEDED'
                        ELSE status
                    END,
                    closed_at = CASE
                        WHEN status IN ('PENDING', 'VERIFIED')
                            THEN GREATEST(
                                CURRENT_TIMESTAMP,
                                created_at,
                                COALESCE(verified_at, created_at)
                            )
                        ELSE closed_at
                    END,
                    email = ?,
                    updated_at = CURRENT_TIMESTAMP
                WHERE email = ?
                """,
                pseudonymEmail,
                formerEmail
        );
    }

    /**
     * Prevents queued or historical verification-decision emails from
     * retaining the former email/username. Pending emails become DEAD and
     * can no longer be dispatched by the outbox worker.
     */
    public void redactVerificationNotificationOutbox(
            UUID targetUserId,
            String pseudonymEmail,
            String pseudonymUsername
    ) {

        jdbcTemplate.update(
                """
                UPDATE affiliation_verification_email_outbox notification
                SET recipient_email = ?,
                    recipient_username = ?,
                    decision_reason = ?,
                    delivery_status = CASE
                        WHEN delivery_status = 'PENDING' THEN 'DEAD'
                        ELSE delivery_status
                    END,
                    last_error = CASE
                        WHEN delivery_status = 'PENDING' THEN ?
                        ELSE NULL
                    END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE notification.verification_record_id IN (
                    SELECT record.id
                    FROM verification_records record
                    WHERE record.user_id = ?
                )
                """,
                pseudonymEmail,
                pseudonymUsername,
                REDACTED_NOTIFICATION_REASON,
                PENDING_NOTIFICATION_CANCELLED_REASON,
                targetUserId
        );
    }

    /**
     * Removes free-text verification decision notes that may contain
     * personally identifying details while retaining the verification
     * outcome, method, reviewer and timestamps.
     */
    public void redactVerificationDecisionReasons(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE verification_records
                SET decision_reason = ?
                WHERE user_id = ?
                  AND decision_reason IS NOT NULL
                """,
                REDACTED_VERIFICATION_REASON,
                targetUserId
        );
    }

    /**
     * Redacts application prose written by a researcher being pseudonymized,
     * and decision notes that may contain applicant details or were authored
     * by that researcher. The application status and relationship history stay.
     */
    public void redactOpportunityApplicationContent(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE opportunity_applications
                SET application_statement = CASE
                        WHEN applicant_user_id = ?
                            THEN 'Application content redacted after account pseudonymization.'
                        ELSE application_statement
                    END,
                    decision_note = CASE
                        WHEN (applicant_user_id = ? OR reviewed_by_user_id = ?)
                             AND decision_note IS NOT NULL
                            THEN 'Decision note redacted after account pseudonymization.'
                        ELSE decision_note
                    END
                WHERE applicant_user_id = ?
                   OR reviewed_by_user_id = ?
                """,
                targetUserId,
                targetUserId,
                targetUserId,
                targetUserId,
                targetUserId
        );
    }


    /**
     * Removes invitation free text authored by or addressed to the target.
     * Pending invitations are cancelled when either participant is removed.
     */
    public void redactOpportunityInvitationContent(UUID targetUserId) {
        jdbcTemplate.update(
                """
                UPDATE opportunity_invitations
                SET invitation_message = CASE
                        WHEN invitation_message IS NOT NULL
                            THEN 'Invitation message redacted after account pseudonymization.'
                        ELSE NULL
                    END,
                    status = CASE
                        WHEN status = 'PENDING' THEN 'CANCELLED'
                        ELSE status
                    END,
                    responded_at = CASE
                        WHEN status = 'PENDING' THEN CURRENT_TIMESTAMP
                        ELSE responded_at
                    END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE inviter_user_id = ?
                   OR invitee_user_id = ?
                """,
                targetUserId,
                targetUserId
        );
    }

    /**
     * Removes identity and opportunity-title snapshots from collaboration
     * email records involving the target. Undelivered messages are made DEAD.
     */
    public void redactCollaborationEmailOutbox(
            UUID targetUserId,
            String pseudonymEmail,
            String pseudonymUsername
    ) {
        jdbcTemplate.update(
                """
                UPDATE collaboration_email_outbox
                SET recipient_email = CASE
                        WHEN recipient_user_id = ? THEN ?
                        ELSE recipient_email
                    END,
                    recipient_username = CASE
                        WHEN recipient_user_id = ? THEN ?
                        ELSE recipient_username
                    END,
                    actor_username = CASE
                        WHEN actor_user_id = ? THEN ?
                        ELSE actor_username
                    END,
                    opportunity_title = CASE
                        WHEN opportunity_title IS NOT NULL
                            THEN 'Opportunity notification content redacted after account pseudonymization.'
                        ELSE NULL
                    END,
                    project_title = CASE
                        WHEN project_title IS NOT NULL
                            THEN 'Project notification content redacted after account pseudonymization.'
                        ELSE NULL
                    END,
                    related_record_title = CASE
                        WHEN related_record_title IS NOT NULL
                            THEN 'Project activity content redacted after account pseudonymization.'
                        ELSE NULL
                    END,
                    notification_detail = NULL,
                    delivery_status = CASE
                        WHEN delivery_status = 'PENDING' THEN 'DEAD'
                        ELSE delivery_status
                    END,
                    last_error = CASE
                        WHEN delivery_status = 'PENDING' THEN ?
                        ELSE last_error
                    END,
                    updated_at = CURRENT_TIMESTAMP
                WHERE recipient_user_id = ?
                   OR actor_user_id = ?
                """,
                targetUserId,
                pseudonymEmail,
                targetUserId,
                pseudonymUsername,
                targetUserId,
                pseudonymUsername,
                PENDING_NOTIFICATION_CANCELLED_REASON,
                targetUserId,
                targetUserId
        );
    }

    /** Closes unreviewed verification requests for an account being removed. */
    public void expirePendingVerificationRecords(UUID targetUserId) {
        jdbcTemplate.update(
                """
                UPDATE verification_records
                SET status = 'EXPIRED',
                    decision_reason = NULL
                WHERE user_id = ?
                  AND status = 'PENDING'
                """,
                targetUserId
        );
    }

    /**
     * Redacts former researcher identity snapshots in verification audit events.
     */
    public void redactAffiliationVerificationAuditEvents(
            UUID targetUserId,
            String pseudonymUsername
    ) {
        jdbcTemplate.update(
                """
                UPDATE affiliation_verification_audit_events audit_event
                SET actor_username = CASE
                        WHEN audit_event.actor_user_id = ? THEN ?
                        ELSE audit_event.actor_username
                    END,
                    reason = CASE
                        WHEN audit_event.reason IS NOT NULL
                            THEN ?
                        ELSE NULL
                    END
                FROM verification_records record
                WHERE audit_event.verification_record_id = record.id
                  AND record.user_id = ?
                """,
                targetUserId,
                pseudonymUsername,
                REDACTED_VERIFICATION_REASON,
                targetUserId
        );
    }

    /**
     * Retains the institutional verification timeline but removes granular
     * department/program information and marks all affiliations as historical.
     */
    public void pseudonymizeAffiliationDetails(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE affiliations
                SET department_name = NULL,
                    program_name = NULL,
                    verification_status = CASE
                        WHEN verification_status = 'PENDING' THEN 'EXPIRED'
                        ELSE verification_status
                    END,
                    is_current = FALSE,
                    updated_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                """,
                targetUserId
        );
    }

    /**
     * Replaces the public profile name, removes free-text biography and
     * hides the profile. Availability and researcher-selected focus areas
     * are deleted because they are personal profile preferences, not
     * institutional verification or authorship history.
     */
    public void pseudonymizeResearcherProfile(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE researcher_profiles
                SET display_name = 'Deleted Researcher',
                    biography = NULL,
                    profile_visibility = 'PRIVATE',
                    availability_timezone = 'UTC',
                    updated_at = CURRENT_TIMESTAMP
                WHERE user_id = ?
                """,
                targetUserId
        );

        jdbcTemplate.update(
                "DELETE FROM researcher_profile_availabilities WHERE user_id = ?",
                targetUserId
        );

        jdbcTemplate.update(
                "DELETE FROM researcher_profile_focus_areas WHERE user_id = ?",
                targetUserId
        );
    }

    /**
     * Redacts all earlier free-text lifecycle reasons for the target. The
     * action type, actor snapshot, status transition and timestamp remain,
     * while arbitrary personal details cannot persist in old reason text.
     */
    public void redactPriorLifecycleReasons(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE account_lifecycle_audit_events
                SET reason = ?
                WHERE target_user_id = ?
                """,
                REDACTED_LIFECYCLE_REASON,
                targetUserId
        );
    }


    /**
     * Redacts private research-project and milestone text when the owner
     * is pseudonymized. Project/milestone relationships, lifecycle statuses,
     * and historical timestamps remain intact.
     */
    public void pseudonymizeResearchProjectWorkspace(UUID targetUserId) {

        jdbcTemplate.update(
                """
                UPDATE research_projects
                SET title = 'Research project content redacted after account pseudonymization.',
                    research_goal = NULL,
                    research_area = NULL,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE owner_user_id = ?
                """,
                targetUserId
        );

        jdbcTemplate.update(
                """
                UPDATE research_project_milestones milestone
                SET title = 'Milestone content redacted after account pseudonymization.',
                    description = NULL,
                    version = milestone.version + 1,
                    updated_at = CURRENT_TIMESTAMP
                FROM research_projects project
                WHERE milestone.project_id = project.id
                  AND project.owner_user_id = ?
                """,
                targetUserId
        );
    }

    /**
     * Redacts user-authored Project collaboration content and keeps work assigned
     * to a usable account. Open work on a Project whose owner is being pseudonymized
     * is closed; work assigned to a departing member in another owner's Project is
     * handed to that Project owner. Audit rows are retained.
     */
    public void pseudonymizeProjectCollaboration(UUID targetUserId) {
        // If the pseudonymized account was only a team member, transfer their
        // unfinished responsibilities to the owner before their membership is revoked.
        jdbcTemplate.update("""
                WITH candidates AS MATERIALIZED (
                    SELECT responsibility.id, responsibility.project_id,
                           responsibility.status AS from_status,
                           responsibility.assigned_to_user_id AS previous_assignee_user_id,
                           project.owner_user_id
                    FROM research_project_responsibilities responsibility
                    JOIN research_projects project ON project.id = responsibility.project_id
                    WHERE responsibility.assigned_to_user_id = ?
                      AND project.owner_user_id <> ?
                      AND responsibility.status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED', 'IN_PROGRESS')
                    FOR UPDATE OF responsibility
                ), updated AS (
                    UPDATE research_project_responsibilities responsibility
                    SET assigned_to_user_id = candidates.owner_user_id,
                        status = CASE WHEN candidates.from_status = 'DECLINED' THEN 'ASSIGNED' ELSE responsibility.status END,
                        accepted_at = CASE WHEN candidates.from_status = 'DECLINED' THEN NULL ELSE responsibility.accepted_at END,
                        version = responsibility.version + 1,
                        updated_at = CURRENT_TIMESTAMP
                    FROM candidates
                    WHERE responsibility.id = candidates.id
                    RETURNING responsibility.id, responsibility.project_id,
                              responsibility.assigned_to_user_id, responsibility.status
                )
                INSERT INTO research_project_responsibility_events (
                    responsibility_id, project_id, actor_user_id, event_type,
                    from_status, to_status, previous_assignee_user_id,
                    new_assignee_user_id, detail, created_at
                )
                SELECT updated.id, updated.project_id, candidates.owner_user_id,
                       'REASSIGNED', candidates.from_status, updated.status,
                       candidates.previous_assignee_user_id, updated.assigned_to_user_id,
                       'Automatically reassigned to the Project Owner after account pseudonymization.',
                       CURRENT_TIMESTAMP
                FROM updated
                JOIN candidates ON candidates.id = updated.id
                """, targetUserId, targetUserId);

        // Apply the same handover rule to unfinished Tasks assigned to the user.
        jdbcTemplate.update("""
                WITH candidates AS MATERIALIZED (
                    SELECT task.id, task.project_id, task.status AS from_status,
                           task.assignee_user_id AS previous_assignee_user_id,
                           project.owner_user_id
                    FROM research_project_tasks task
                    JOIN research_projects project ON project.id = task.project_id
                    WHERE task.assignee_user_id = ?
                      AND project.owner_user_id <> ?
                      AND task.status IN ('TODO', 'IN_PROGRESS', 'BLOCKED', 'IN_REVIEW', 'CHANGES_REQUESTED')
                    FOR UPDATE OF task
                ), updated AS (
                    UPDATE research_project_tasks task
                    SET assignee_user_id = candidates.owner_user_id,
                        version = task.version + 1,
                        updated_at = CURRENT_TIMESTAMP
                    FROM candidates
                    WHERE task.id = candidates.id
                    RETURNING task.id, task.project_id, task.assignee_user_id, task.status
                )
                INSERT INTO research_project_task_events (
                    task_id, project_id, actor_user_id, event_type,
                    from_status, to_status, previous_assignee_user_id,
                    new_assignee_user_id, detail, created_at
                )
                SELECT updated.id, updated.project_id, candidates.owner_user_id,
                       'REASSIGNED', candidates.from_status, updated.status,
                       candidates.previous_assignee_user_id, updated.assignee_user_id,
                       'Automatically reassigned to the Project Owner after account pseudonymization.',
                       CURRENT_TIMESTAMP
                FROM updated
                JOIN candidates ON candidates.id = updated.id
                """, targetUserId, targetUserId);

        // If the account owned the Project, all of its team memberships have
        // already been revoked. Close unfinished work instead of leaving it
        // assigned to former team members on an ownerless workspace.
        jdbcTemplate.update("""
                WITH candidates AS MATERIALIZED (
                    SELECT responsibility.id, responsibility.project_id,
                           responsibility.status AS from_status,
                           responsibility.assigned_to_user_id,
                           project.owner_user_id
                    FROM research_project_responsibilities responsibility
                    JOIN research_projects project ON project.id = responsibility.project_id
                    WHERE project.owner_user_id = ?
                      AND responsibility.status IN ('ASSIGNED', 'ACCEPTED', 'DECLINED', 'IN_PROGRESS')
                    FOR UPDATE OF responsibility
                ), updated AS (
                    UPDATE research_project_responsibilities responsibility
                    SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP,
                        version = responsibility.version + 1, updated_at = CURRENT_TIMESTAMP
                    FROM candidates
                    WHERE responsibility.id = candidates.id
                    RETURNING responsibility.id, responsibility.project_id, responsibility.status
                )
                INSERT INTO research_project_responsibility_events (
                    responsibility_id, project_id, actor_user_id, event_type,
                    from_status, to_status, previous_assignee_user_id,
                    new_assignee_user_id, detail, created_at
                )
                SELECT updated.id, updated.project_id, candidates.owner_user_id,
                       'CANCELLED', candidates.from_status, updated.status,
                       candidates.assigned_to_user_id, candidates.assigned_to_user_id,
                       'Automatically cancelled after the Project owner account was pseudonymized.',
                       CURRENT_TIMESTAMP
                FROM updated
                JOIN candidates ON candidates.id = updated.id
                """, targetUserId);

        jdbcTemplate.update("""
                WITH candidates AS MATERIALIZED (
                    SELECT task.id, task.project_id, task.status AS from_status,
                           task.assignee_user_id, project.owner_user_id
                    FROM research_project_tasks task
                    JOIN research_projects project ON project.id = task.project_id
                    WHERE project.owner_user_id = ?
                      AND task.status IN ('TODO', 'IN_PROGRESS', 'BLOCKED', 'IN_REVIEW', 'CHANGES_REQUESTED')
                    FOR UPDATE OF task
                ), updated AS (
                    UPDATE research_project_tasks task
                    SET status = 'CANCELLED', cancelled_at = CURRENT_TIMESTAMP,
                        version = task.version + 1, updated_at = CURRENT_TIMESTAMP
                    FROM candidates
                    WHERE task.id = candidates.id
                    RETURNING task.id, task.project_id, task.status
                )
                INSERT INTO research_project_task_events (
                    task_id, project_id, actor_user_id, event_type,
                    from_status, to_status, previous_assignee_user_id,
                    new_assignee_user_id, detail, created_at
                )
                SELECT updated.id, updated.project_id, candidates.owner_user_id,
                       'CANCELLED', candidates.from_status, updated.status,
                       candidates.assignee_user_id, candidates.assignee_user_id,
                       'Automatically cancelled after the Project owner account was pseudonymized.',
                       CURRENT_TIMESTAMP
                FROM updated
                JOIN candidates ON candidates.id = updated.id
                """, targetUserId);

        jdbcTemplate.update("""
                UPDATE research_project_responsibilities
                SET title = CASE WHEN created_by_user_id = ? THEN 'Responsibility content redacted after account pseudonymization.' ELSE title END,
                    description = CASE WHEN created_by_user_id = ? THEN NULL ELSE description END,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE created_by_user_id = ? OR assigned_to_user_id = ?
                   OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId, targetUserId, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_responsibility_events
                SET detail = CASE WHEN detail IS NOT NULL THEN 'Responsibility event detail redacted after account pseudonymization.' ELSE NULL END
                WHERE actor_user_id = ? OR previous_assignee_user_id = ? OR new_assignee_user_id = ?
                   OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_tasks
                SET title = CASE WHEN created_by_user_id = ? THEN 'Task content redacted after account pseudonymization.' ELSE title END,
                    description = CASE WHEN created_by_user_id = ? THEN NULL ELSE description END,
                    blocked_reason = CASE WHEN created_by_user_id = ? OR assignee_user_id = ?
                        OR EXISTS (
                            SELECT 1 FROM research_project_task_events task_event
                            WHERE task_event.task_id = research_project_tasks.id
                              AND task_event.previous_assignee_user_id = ?
                        )
                        THEN CASE WHEN blocked_reason IS NOT NULL THEN 'Blocked reason redacted after account pseudonymization.' ELSE NULL END
                        ELSE blocked_reason END,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE created_by_user_id = ? OR assignee_user_id = ?
                   OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId, targetUserId, targetUserId, targetUserId, targetUserId, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_task_events
                SET detail = CASE WHEN detail IS NOT NULL THEN 'Task event detail redacted after account pseudonymization.' ELSE NULL END
                WHERE actor_user_id = ? OR previous_assignee_user_id = ? OR new_assignee_user_id = ?
                   OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_contributions
                SET title = 'Contribution content redacted after account pseudonymization.',
                    description = 'Contribution content redacted after account pseudonymization.',
                    evidence_reference = NULL,
                    review_comment = CASE WHEN review_comment IS NOT NULL THEN 'Review content redacted after account pseudonymization.' ELSE NULL END,
                    dispute_reason = CASE WHEN dispute_reason IS NOT NULL THEN 'Dispute content redacted after account pseudonymization.' ELSE NULL END,
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE contributor_user_id = ? OR reviewed_by_user_id = ?
                   OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_contribution_events
                SET detail = CASE WHEN detail IS NOT NULL THEN 'Contribution event detail redacted after account pseudonymization.' ELSE NULL END
                WHERE actor_user_id = ? OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_working_agreements
                SET title = 'Working Agreement redacted after account pseudonymization.',
                    content = 'Working Agreement content redacted after account pseudonymization.',
                    version = version + 1,
                    updated_at = CURRENT_TIMESTAMP
                WHERE created_by_user_id = ? OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_working_agreement_acknowledgements
                SET comment = CASE WHEN comment IS NOT NULL THEN 'Agreement acknowledgement comment redacted after account pseudonymization.' ELSE NULL END,
                    version = version + 1
                WHERE member_user_id = ? OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId);
        jdbcTemplate.update("""
                UPDATE research_project_agreement_acknowledgement_events
                SET comment = CASE WHEN comment IS NOT NULL THEN 'Agreement acknowledgement event redacted after account pseudonymization.' ELSE NULL END
                WHERE member_user_id = ? OR project_id IN (SELECT id FROM research_projects WHERE owner_user_id = ?)
                """, targetUserId, targetUserId);
    }

}
