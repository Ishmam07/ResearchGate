
package com.researchconnect.dto;

import java.util.List;

public record ResearchProjectPageResponse(

        List<ResearchProjectSummaryResponse> content,

        int page,

        int size,

        long totalElements,

        int totalPages,

        boolean first,

        boolean last

) {
}
