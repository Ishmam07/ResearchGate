package com.researchconnect.dto;

import com.researchconnect.enums.AccountType;

import java.util.List;

public record AdminUserDirectoryResponse(
        List<AdminUserDirectoryItem> items,
        AccountType accountType,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last,
        boolean hasNext
) {

    public AdminUserDirectoryResponse {
        items = List.copyOf(items);
    }
}
