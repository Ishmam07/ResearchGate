package com.researchconnect.dto;
import com.researchconnect.enums.ProjectAgreementAcknowledgementStatus;
import jakarta.validation.constraints.*;
public record ProjectWorkingAgreementAcknowledgementRequest(@NotNull ProjectAgreementAcknowledgementStatus status,@Size(max=1500) String comment,@PositiveOrZero Long expectedVersion) {}
