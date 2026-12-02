package com.researchconnect.controller;

import com.researchconnect.dto.AdminMonitoringOverviewResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminMonitoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/monitoring")
public class AdminMonitoringController {

    private final AdminMonitoringService adminMonitoringService;

    public AdminMonitoringController(AdminMonitoringService adminMonitoringService) {
        this.adminMonitoringService = adminMonitoringService;
    }

    @GetMapping("/overview")
    public ResponseEntity<AdminMonitoringOverviewResponse> getOverview(
            @AuthenticationPrincipal ResearchConnectUserDetails principal
    ) {
        return ResponseEntity.ok(
                adminMonitoringService.getOverview(principal.getUserId())
        );
    }
}
