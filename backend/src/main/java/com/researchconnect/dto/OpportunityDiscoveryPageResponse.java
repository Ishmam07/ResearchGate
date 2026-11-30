package com.researchconnect.dto;

import java.util.List;

public record OpportunityDiscoveryPageResponse(

        List<OpportunityDiscoveryResponse> content,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last

) {
}