package com.researchconnect.dto;

import java.util.List;

public record AdminAdministratorDirectoryResponse(
        List<AdminAdministratorDirectoryItem> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext
) {

    public AdminAdministratorDirectoryResponse {
        items = List.copyOf(items);
    }
}
