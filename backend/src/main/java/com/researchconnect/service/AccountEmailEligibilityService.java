
package com.researchconnect.service;

import com.researchconnect.enums.AccountType;

public interface AccountEmailEligibilityService {

    String validateAndNormalize(
            String email,
            AccountType accountType
    );
}
