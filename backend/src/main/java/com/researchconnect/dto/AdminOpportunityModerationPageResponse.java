package com.researchconnect.dto;

import java.util.List;

public record AdminOpportunityModerationPageResponse(
        List<AdminOpportunityModerationItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
