package com.researchconnect.dto;

import java.util.List;

public record AdminOpportunityModerationAuditHistoryResponse(
        List<AdminOpportunityModerationAuditItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
