package com.researchconnect.service;

import com.researchconnect.dto.PasswordResetCompletionRequest;
import com.researchconnect.dto.PasswordResetCompletionResponse;

public interface PasswordResetService {

    PasswordResetCompletionResponse completePasswordReset(
            PasswordResetCompletionRequest request
    );
}