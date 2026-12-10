package com.researchconnect.dto;

import java.util.List;

public record AdminCollaborationRequestAuditHistoryResponse(
        List<AdminCollaborationRequestAuditItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
}
