package com.researchconnect.dto;

import java.util.List;

public record AdminAffiliationVerificationQueueResponse(

        List<AdminAffiliationVerificationQueueItem> items,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last,

        boolean hasNext

) {

    public AdminAffiliationVerificationQueueResponse {
        items = List.copyOf(items);
    }
}
