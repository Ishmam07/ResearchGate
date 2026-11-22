
package com.researchconnect.service;

import com.researchconnect.enums.AccountType;

public interface AccountEmailEligibilityService {

    ValidatedAccountEmail validateAndClassify(String email);

    record ValidatedAccountEmail(
            String normalizedEmail,
            AccountType accountType
    ) {
    }
}
