package com.researchconnect.service;

import com.researchconnect.dto.AdminAccountLifecycleAuditHistoryResponse;

import java.util.UUID;

/**
 * Administrative account lifecycle operations.
 */
public interface AdminAccountLifecycleService {

    /**
     * Temporarily deactivate an eligible Student or Faculty account.
     *
     * @param authenticatedAdminId authenticated administrator's user ID
     * @param targetUserId account that must be deactivated
     * @param confirmation explicit confirmation supplied by the administrator
     * @param reason administrative reason for the action
     */
    void deactivateAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    );


    /**
     * Reactivates an eligible previously deactivated Student
     * or Faculty account.
     *
     * @param authenticatedAdminId authenticated administrator's user ID
     * @param targetUserId account that must be reactivated
     * @param confirmation explicit confirmation supplied by the administrator
     * @param reason administrative reason for the action
     */
    void reactivateAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    );


    /**
     * Permanently pseudonymizes an eligible Student/Faculty account while
     * preserving institutional verification and historical relationships.
     *
     * @param authenticatedAdminId active Admin performing the operation
     * @param targetUserId Student/Faculty account to pseudonymize
     * @param confirmation explicit DELETE confirmation
     * @param reason administrative reason; must not contain direct target identifiers
     */
    void pseudonymizeAccount(
            UUID authenticatedAdminId,
            UUID targetUserId,
            String confirmation,
            String reason
    );

    /**
     * Returns paginated account lifecycle history for an eligible
     * Student/Faculty account, including terminally pseudonymized accounts.
     */
    AdminAccountLifecycleAuditHistoryResponse getAccountLifecycleAuditHistory(
            UUID authenticatedAdminId,
            UUID targetUserId,
            int page,
            int size
    );
}
