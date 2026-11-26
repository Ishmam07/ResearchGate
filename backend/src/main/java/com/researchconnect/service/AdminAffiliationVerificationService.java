package com.researchconnect.service;

import com.researchconnect.dto.AdminAffiliationVerificationDecisionRequest;
import com.researchconnect.dto.AdminAffiliationVerificationAuditHistoryResponse;
import com.researchconnect.dto.AdminAffiliationVerificationDecisionResponse;
import com.researchconnect.dto.AdminAffiliationVerificationQueueResponse;
import com.researchconnect.dto.PrivateVerificationDocumentContent;

import java.util.UUID;

public interface AdminAffiliationVerificationService {

    // ==========================================
    // GET PENDING VERIFICATION QUEUE
    // ==========================================

    AdminAffiliationVerificationQueueResponse getPendingQueue(
            UUID authenticatedAdminId,
            int page,
            int size
    );

    // ==========================================
    // VIEW PRIVATE ID-CARD DOCUMENT
    // ==========================================

    PrivateVerificationDocumentContent getPendingDocument(
            UUID authenticatedAdminId,
            UUID verificationRecordId
    );

    AdminAffiliationVerificationAuditHistoryResponse getAuditHistory(
            UUID authenticatedAdminId,
            UUID verificationRecordId,
            int page,
            int size
    );

    // ==========================================
    // APPROVE OR REJECT AFFILIATION
    // ==========================================

    AdminAffiliationVerificationDecisionResponse decide(
            UUID authenticatedAdminId,
            UUID verificationRecordId,
            AdminAffiliationVerificationDecisionRequest request
    );
}