package com.researchconnect.dto;

import java.util.List;

public record ProjectWorkingAgreementAcknowledgementPageResponse(
        List<ProjectWorkingAgreementMemberStatusResponse> content,
        int totalMembers,
        int acknowledged,
        int changesRequested,
        int pending
) {}
