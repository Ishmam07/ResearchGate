package com.researchconnect.dto;
import java.util.List;
public record ResearchProjectInvitationPageResponse(
        List<ResearchProjectInvitationResponse> content,
        int page, int size, long totalElements, int totalPages, boolean first, boolean last
) {}
