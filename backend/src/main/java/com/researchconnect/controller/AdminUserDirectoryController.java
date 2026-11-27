package com.researchconnect.controller;

import com.researchconnect.dto.AdminAdministratorDirectoryResponse;
import com.researchconnect.dto.AdminUserDetailsResponse;
import com.researchconnect.dto.AdminUserDirectoryResponse;
import com.researchconnect.enums.AccountStatus;
import com.researchconnect.enums.AccountType;
import com.researchconnect.enums.AffiliationVerificationStatus;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminUserDirectoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Read-only Admin directories for Student/Faculty accounts and Admin accounts.
 * Account-changing actions are intentionally implemented in a later sub-phase.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminUserDirectoryController {

    private final AdminUserDirectoryService adminUserDirectoryService;

    @GetMapping("/users")
    public ResponseEntity<AdminUserDirectoryResponse> getResearcherDirectory(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam AccountType accountType,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(required = false)
            AffiliationVerificationStatus verificationStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                adminUserDirectoryService.getResearcherDirectory(
                        principal.getUserId(),
                        accountType,
                        query,
                        accountStatus,
                        verificationStatus,
                        page,
                        size
                )
        );
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<AdminUserDetailsResponse> getResearcherDetails(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @PathVariable UUID userId
    ) {
        return ResponseEntity.ok(
                adminUserDirectoryService.getResearcherDetails(
                        principal.getUserId(),
                        userId
                )
        );
    }

    @GetMapping("/administrators")
    public ResponseEntity<AdminAdministratorDirectoryResponse>
    getAdministratorDirectory(
            @AuthenticationPrincipal ResearchConnectUserDetails principal,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) AccountStatus accountStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
                adminUserDirectoryService.getAdministratorDirectory(
                        principal.getUserId(),
                        query,
                        accountStatus,
                        page,
                        size
                )
        );
    }
}
