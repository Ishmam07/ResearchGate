package com.researchconnect.dto;
import jakarta.validation.constraints.*;
public record ProjectWorkingAgreementDraftRequest(@NotBlank @Size(min=3,max=180) String title,@NotBlank @Size(min=20,max=20000) String content) {}
