
package com.researchconnect.service;

import com.researchconnect.dto.SignupCompletionRequest;
import com.researchconnect.dto.SignupCompletionResponse;

public interface SignupCompletionService {

    SignupCompletionResponse completeSignup(
            SignupCompletionRequest request
    );
}
