
package com.researchconnect.service;

import com.researchconnect.dto.AffiliationResponse;
import com.researchconnect.dto.AffiliationUpdateRequest;

import java.util.List;
import java.util.UUID;

public interface AffiliationService {

    List<AffiliationResponse> getMyAffiliations(
            UUID authenticatedUserId
    );

    AffiliationResponse updateMyAffiliation(
            UUID authenticatedUserId,
            UUID affiliationId,
            AffiliationUpdateRequest request
    );
}
