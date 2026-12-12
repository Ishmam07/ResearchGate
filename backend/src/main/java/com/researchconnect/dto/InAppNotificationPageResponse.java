package com.researchconnect.dto;

import java.util.List;

public record InAppNotificationPageResponse(
        List<InAppNotificationResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        long unreadCount
) {
}
