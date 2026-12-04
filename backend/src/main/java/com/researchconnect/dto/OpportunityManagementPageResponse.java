package com.researchconnect.dto;

import java.util.List;

public record OpportunityManagementPageResponse(
        List<OpportunityManagementSummaryResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
