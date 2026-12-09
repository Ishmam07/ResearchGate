package com.researchconnect.dto;

import com.researchconnect.enums.ProjectAgreementAcknowledgementStatus;
import java.time.Instant;
import java.util.UUID;

/** Current acknowledgement state for one active Project team member. A null status means pending. */
public record ProjectWorkingAgreementMemberStatusResponse(
        UUID memberUserId,
        String memberUsername,
        ProjectAgreementAcknowledgementStatus status,
        String comment,
        Instant actedAt,
        Long version
) {}
