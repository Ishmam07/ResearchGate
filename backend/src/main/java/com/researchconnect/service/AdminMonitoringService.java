package com.researchconnect.service;

import com.researchconnect.dto.AdminMonitoringOverviewResponse;

import java.util.UUID;

public interface AdminMonitoringService {

    AdminMonitoringOverviewResponse getOverview(UUID authenticatedAdminId);
}
