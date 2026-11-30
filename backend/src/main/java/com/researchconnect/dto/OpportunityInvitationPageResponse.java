package com.researchconnect.dto;

import java.util.List;

public record OpportunityInvitationPageResponse(

        List<OpportunityInvitationResponse> content,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last

) {
}
