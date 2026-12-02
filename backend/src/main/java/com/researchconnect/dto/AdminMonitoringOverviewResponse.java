package com.researchconnect.dto;

import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Read-only institutional monitoring snapshot for the Admin dashboard.
 * Account cohorts are role-based and may overlap for mixed-role accounts.
 */
public record AdminMonitoringOverviewResponse(
        Instant generatedAt,
        AccountMetrics accounts,
        AffiliationMetrics affiliations,
        OpportunityMetrics opportunities,
        List<MonthlyRegistration> monthlyRegistrations,
        List<RecentAdminAction> recentAdminActions
) {

    public record AccountMetrics(
            AccountStatusSummary students,
            AccountStatusSummary faculty,
            AccountStatusSummary administrators
    ) {
    }

    public record AccountStatusSummary(
            long total,
            Map<AccountStatus, Long> byStatus
    ) {
    }

    public record AffiliationMetrics(
            AffiliationStatusSummary students,
            AffiliationStatusSummary faculty
    ) {
    }

    public record AffiliationStatusSummary(
            long total,
            Map<AffiliationVerificationStatus, Long> byStatus
    ) {
    }

    public record OpportunityMetrics(
            long total,
            Map<OpportunityStatus, Long> byStatus
    ) {
    }

    public record MonthlyRegistration(
            String month,
            long registrations
    ) {
    }

    /**
     * A privacy-minimized event summary. Target identifiers and free-text
     * audit reasons are intentionally excluded from the overview response.
     */
    public record RecentAdminAction(
            String category,
            String actionType,
            String actorUsername,
            Instant occurredAt
    ) {
    }
}
