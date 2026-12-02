package com.researchconnect.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;

/**
 * Read-only aggregate queries used by the Admin institutional dashboard.
 * Queries deliberately return aggregate counts or privacy-minimized audit
 * summaries; they never return account email addresses or profile contents.
 */
@Repository
public class AdminMonitoringRepository {

    private static final String ACCOUNT_STATUS_COUNTS_SQL = """
            SELECT
                user_role.role_code AS role_code,
                account.account_status AS account_status,
                COUNT(DISTINCT account.id) AS account_count
            FROM user_roles user_role
            JOIN users account
              ON account.id = user_role.user_id
            WHERE user_role.role_code IN ('STUDENT', 'FACULTY', 'ADMIN')
            GROUP BY user_role.role_code, account.account_status
            ORDER BY user_role.role_code, account.account_status
            """;

    private static final String CURRENT_AFFILIATION_COUNTS_SQL = """
            SELECT
                affiliation.affiliation_type AS affiliation_type,
                affiliation.verification_status AS verification_status,
                COUNT(*) AS affiliation_count
            FROM affiliations affiliation
            JOIN users account
              ON account.id = affiliation.user_id
            JOIN user_roles user_role
              ON user_role.user_id = account.id
             AND user_role.role_code = affiliation.affiliation_type
            WHERE affiliation.is_current = TRUE
              AND account.account_status <> 'DELETED'
            GROUP BY affiliation.affiliation_type,
                     affiliation.verification_status
            ORDER BY affiliation.affiliation_type,
                     affiliation.verification_status
            """;

    private static final String OPPORTUNITY_STATUS_COUNTS_SQL = """
            SELECT
                opportunity.status AS opportunity_status,
                COUNT(*) AS opportunity_count
            FROM research_opportunities opportunity
            GROUP BY opportunity.status
            ORDER BY opportunity.status
            """;

    private static final String MONTHLY_RESEARCHER_REGISTRATIONS_SQL = """
            WITH month_series AS (
                SELECT generate_series(
                    date_trunc('month', CURRENT_TIMESTAMP) - INTERVAL '5 months',
                    date_trunc('month', CURRENT_TIMESTAMP),
                    INTERVAL '1 month'
                ) AS month_start
            ), researcher_registrations AS (
                SELECT
                    date_trunc('month', account.created_at) AS month_start,
                    COUNT(DISTINCT account.id) AS registration_count
                FROM users account
                WHERE account.created_at >= (
                    date_trunc('month', CURRENT_TIMESTAMP) - INTERVAL '5 months'
                )
                  AND EXISTS (
                      SELECT 1
                      FROM user_roles user_role
                      WHERE user_role.user_id = account.id
                        AND user_role.role_code IN ('STUDENT', 'FACULTY')
                  )
                GROUP BY date_trunc('month', account.created_at)
            )
            SELECT
                TO_CHAR(month_series.month_start, 'YYYY-MM') AS month,
                COALESCE(researcher_registrations.registration_count, 0)
                    AS registrations
            FROM month_series
            LEFT JOIN researcher_registrations
              ON researcher_registrations.month_start = month_series.month_start
            ORDER BY month_series.month_start
            """;

    private static final String RECENT_ADMIN_ACTIONS_SQL = """
            SELECT
                recent_action.category,
                recent_action.action_type,
                recent_action.actor_username,
                recent_action.occurred_at
            FROM (
                SELECT
                    'ACCOUNT_LIFECYCLE'::VARCHAR(40) AS category,
                    lifecycle.action_type::VARCHAR(40) AS action_type,
                    lifecycle.actor_username_snapshot AS actor_username,
                    lifecycle.occurred_at AS occurred_at,
                    lifecycle.id::TEXT AS source_id
                FROM account_lifecycle_audit_events lifecycle

                UNION ALL

                SELECT
                    'AFFILIATION_VERIFICATION'::VARCHAR(40) AS category,
                    verification.event_type::VARCHAR(40) AS action_type,
                    verification.actor_username AS actor_username,
                    verification.occurred_at AS occurred_at,
                    verification.id::TEXT AS source_id
                FROM affiliation_verification_audit_events verification
            ) recent_action
            ORDER BY recent_action.occurred_at DESC,
                     recent_action.source_id DESC
            LIMIT 10
            """;

    private final JdbcTemplate jdbcTemplate;

    public AdminMonitoringRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<AccountStatusCount> findAccountStatusCounts() {
        return jdbcTemplate.query(
                ACCOUNT_STATUS_COUNTS_SQL,
                (resultSet, rowNumber) -> new AccountStatusCount(
                        resultSet.getString("role_code"),
                        resultSet.getString("account_status"),
                        resultSet.getLong("account_count")
                )
        );
    }

    public List<AffiliationStatusCount> findCurrentAffiliationStatusCounts() {
        return jdbcTemplate.query(
                CURRENT_AFFILIATION_COUNTS_SQL,
                (resultSet, rowNumber) -> new AffiliationStatusCount(
                        resultSet.getString("affiliation_type"),
                        resultSet.getString("verification_status"),
                        resultSet.getLong("affiliation_count")
                )
        );
    }

    public List<OpportunityStatusCount> findOpportunityStatusCounts() {
        return jdbcTemplate.query(
                OPPORTUNITY_STATUS_COUNTS_SQL,
                (resultSet, rowNumber) -> new OpportunityStatusCount(
                        resultSet.getString("opportunity_status"),
                        resultSet.getLong("opportunity_count")
                )
        );
    }

    public List<MonthlyRegistrationCount> findMonthlyResearcherRegistrations() {
        return jdbcTemplate.query(
                MONTHLY_RESEARCHER_REGISTRATIONS_SQL,
                (resultSet, rowNumber) -> new MonthlyRegistrationCount(
                        resultSet.getString("month"),
                        resultSet.getLong("registrations")
                )
        );
    }

    public List<RecentAdminActionRow> findRecentAdminActions() {
        return jdbcTemplate.query(
                RECENT_ADMIN_ACTIONS_SQL,
                (resultSet, rowNumber) -> {
                    Timestamp occurredAt = resultSet.getTimestamp("occurred_at");
                    return new RecentAdminActionRow(
                            resultSet.getString("category"),
                            resultSet.getString("action_type"),
                            resultSet.getString("actor_username"),
                            occurredAt == null ? null : occurredAt.toInstant()
                    );
                }
        );
    }

    public record AccountStatusCount(
            String roleCode,
            String accountStatus,
            long count
    ) {
    }

    public record AffiliationStatusCount(
            String affiliationType,
            String verificationStatus,
            long count
    ) {
    }

    public record OpportunityStatusCount(
            String opportunityStatus,
            long count
    ) {
    }

    public record MonthlyRegistrationCount(
            String month,
            long registrations
    ) {
    }

    public record RecentAdminActionRow(
            String category,
            String actionType,
            String actorUsername,
            java.time.Instant occurredAt
    ) {
    }
}
