package com.researchconnect.service.impl;
import java.util.UUID;

import com.researchconnect.dto.AdminMonitoringOverviewResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.enums.OpportunityStatus;
import com.researchconnect.repository.AdminMonitoringRepository;
import com.researchconnect.repository.AdminMonitoringRepository.AccountStatusCount;
import com.researchconnect.repository.AdminMonitoringRepository.AffiliationStatusCount;
import com.researchconnect.repository.AdminMonitoringRepository.MonthlyRegistrationCount;
import com.researchconnect.repository.AdminMonitoringRepository.OpportunityStatusCount;
import com.researchconnect.repository.AdminMonitoringRepository.RecentAdminActionRow;
import com.researchconnect.service.AdminAuthorizationService;
import com.researchconnect.service.AdminMonitoringService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminMonitoringServiceImpl implements AdminMonitoringService {

    private static final String STUDENT_ROLE = "STUDENT";
    private static final String FACULTY_ROLE = "FACULTY";
    private static final String ADMIN_ROLE = "ADMIN";

    private final AdminAuthorizationService adminAuthorizationService;
    private final AdminMonitoringRepository adminMonitoringRepository;

    public AdminMonitoringServiceImpl(
            AdminAuthorizationService adminAuthorizationService,
            AdminMonitoringRepository adminMonitoringRepository
    ) {
        this.adminAuthorizationService = adminAuthorizationService;
        this.adminMonitoringRepository = adminMonitoringRepository;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminMonitoringOverviewResponse getOverview(UUID authenticatedAdminId) {
        adminAuthorizationService.requireActiveAdmin(authenticatedAdminId);

        List<AccountStatusCount> accountRows =
                adminMonitoringRepository.findAccountStatusCounts();
        List<AffiliationStatusCount> affiliationRows =
                adminMonitoringRepository.findCurrentAffiliationStatusCounts();
        List<OpportunityStatusCount> opportunityRows =
                adminMonitoringRepository.findOpportunityStatusCounts();
        List<MonthlyRegistrationCount> monthlyRows =
                adminMonitoringRepository.findMonthlyResearcherRegistrations();
        List<RecentAdminActionRow> recentActionRows =
                adminMonitoringRepository.findRecentAdminActions();

        AdminMonitoringOverviewResponse.AccountMetrics accounts =
                new AdminMonitoringOverviewResponse.AccountMetrics(
                        summarizeAccounts(accountRows, STUDENT_ROLE),
                        summarizeAccounts(accountRows, FACULTY_ROLE),
                        summarizeAccounts(accountRows, ADMIN_ROLE)
                );

        AdminMonitoringOverviewResponse.AffiliationMetrics affiliations =
                new AdminMonitoringOverviewResponse.AffiliationMetrics(
                        summarizeAffiliations(affiliationRows, STUDENT_ROLE),
                        summarizeAffiliations(affiliationRows, FACULTY_ROLE)
                );

        AdminMonitoringOverviewResponse.OpportunityMetrics opportunities =
                summarizeOpportunities(opportunityRows);

        List<AdminMonitoringOverviewResponse.MonthlyRegistration> monthlyRegistrations =
                monthlyRows.stream()
                        .map(row -> new AdminMonitoringOverviewResponse.MonthlyRegistration(
                                row.month(),
                                row.registrations()
                        ))
                        .toList();

        List<AdminMonitoringOverviewResponse.RecentAdminAction> recentAdminActions =
                recentActionRows.stream()
                        .map(this::toRecentAdminAction)
                        .toList();

        return new AdminMonitoringOverviewResponse(
                Instant.now(),
                accounts,
                affiliations,
                opportunities,
                monthlyRegistrations,
                recentAdminActions
        );
    }

    private AdminMonitoringOverviewResponse.AccountStatusSummary summarizeAccounts(
            List<AccountStatusCount> rows,
            String roleCode
    ) {
        Map<AccountStatus, Long> counts = new EnumMap<>(AccountStatus.class);
        for (AccountStatus status : AccountStatus.values()) {
            counts.put(status, 0L);
        }

        rows.stream()
                .filter(row -> roleCode.equals(row.roleCode()))
                .forEach(row -> counts.put(
                        AccountStatus.valueOf(row.accountStatus()),
                        row.count()
                ));

        return new AdminMonitoringOverviewResponse.AccountStatusSummary(
                sum(counts),
                counts
        );
    }

    private AdminMonitoringOverviewResponse.AffiliationStatusSummary summarizeAffiliations(
            List<AffiliationStatusCount> rows,
            String affiliationType
    ) {
        Map<AffiliationVerificationStatus, Long> counts =
                new EnumMap<>(AffiliationVerificationStatus.class);
        for (AffiliationVerificationStatus status : AffiliationVerificationStatus.values()) {
            counts.put(status, 0L);
        }

        rows.stream()
                .filter(row -> affiliationType.equals(row.affiliationType()))
                .forEach(row -> counts.put(
                        AffiliationVerificationStatus.valueOf(row.verificationStatus()),
                        row.count()
                ));

        return new AdminMonitoringOverviewResponse.AffiliationStatusSummary(
                sum(counts),
                counts
        );
    }

    private AdminMonitoringOverviewResponse.OpportunityMetrics summarizeOpportunities(
            List<OpportunityStatusCount> rows
    ) {
        Map<OpportunityStatus, Long> counts = new EnumMap<>(OpportunityStatus.class);
        for (OpportunityStatus status : OpportunityStatus.values()) {
            counts.put(status, 0L);
        }

        rows.forEach(row -> counts.put(
                OpportunityStatus.valueOf(row.opportunityStatus()),
                row.count()
        ));

        return new AdminMonitoringOverviewResponse.OpportunityMetrics(
                sum(counts),
                counts
        );
    }

    private long sum(Map<? extends Enum<?>, Long> counts) {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }

    private AdminMonitoringOverviewResponse.RecentAdminAction toRecentAdminAction(
            RecentAdminActionRow row
    ) {
        return new AdminMonitoringOverviewResponse.RecentAdminAction(
                row.category(),
                row.actionType(),
                row.actorUsername(),
                row.occurredAt()
        );
    }
}
