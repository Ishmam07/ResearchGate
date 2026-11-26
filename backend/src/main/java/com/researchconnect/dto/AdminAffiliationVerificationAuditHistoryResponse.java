package com.researchconnect.dto;

import java.util.List;

public record AdminAffiliationVerificationAuditHistoryResponse(

        List<AdminAffiliationVerificationAuditItem> items,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last,

        boolean hasNext

) {

    public AdminAffiliationVerificationAuditHistoryResponse {
        items = List.copyOf(items);
    }
}
