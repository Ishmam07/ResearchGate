package com.researchconnect.controller;

import com.researchconnect.dto.AdminAccountDeactivationRequest;
import com.researchconnect.dto.AdminAccountPseudonymizationRequest;
import com.researchconnect.dto.AdminAccountLifecycleAuditHistoryResponse;
import com.researchconnect.security.ResearchConnectUserDetails;
import com.researchconnect.service.AdminAccountLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.researchconnect.dto.AdminAccountReactivationRequest;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class AdminAccountLifecycleController {

    private final AdminAccountLifecycleService lifecycleService;

    /**
     * Temporarily deactivates an eligible Student or Faculty account.
     */
    @PutMapping("/{userId}/deactivation")
    public ResponseEntity<Void> deactivateAccount(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID userId,

            @Valid @RequestBody
            AdminAccountDeactivationRequest request

    ) {

        lifecycleService.deactivateAccount(
                principal.getUserId(),
                userId,
                request.confirmation(),
                request.reason()
        );

        return ResponseEntity.noContent().build();
    }

    /**
     * Reactivates an eligible previously deactivated Student
     * or Faculty account.
     */
    @PutMapping("/{userId}/reactivation")
    public ResponseEntity<Void> reactivateAccount(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID userId,

            @Valid @RequestBody
            AdminAccountReactivationRequest request

    ) {

        lifecycleService.reactivateAccount(
                principal.getUserId(),
                userId,
                request.confirmation(),
                request.reason()
        );

        return ResponseEntity.noContent().build();
    }


    /**
     * Permanently pseudonymizes a Student/Faculty account. This is not a
     * physical DELETE: historical verification relationships and audit
     * records are retained under a non-identifying account tombstone.
     */
    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> pseudonymizeAccount(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID userId,

            @Valid @RequestBody
            AdminAccountPseudonymizationRequest request

    ) {

        lifecycleService.pseudonymizeAccount(
                principal.getUserId(),
                userId,
                request.confirmation(),
                request.reason()
        );

        return ResponseEntity.noContent().build();
    }

    /** Returns paginated lifecycle audit history for a researcher account. */
    @GetMapping("/{userId}/lifecycle-audit-events")
    public ResponseEntity<AdminAccountLifecycleAuditHistoryResponse>
    getAccountLifecycleAuditHistory(

            @AuthenticationPrincipal
            ResearchConnectUserDetails principal,

            @PathVariable UUID userId,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "20") int size

    ) {

        return ResponseEntity.ok(
                lifecycleService.getAccountLifecycleAuditHistory(
                        principal.getUserId(),
                        userId,
                        page,
                        size
                )
        );
    }
}
