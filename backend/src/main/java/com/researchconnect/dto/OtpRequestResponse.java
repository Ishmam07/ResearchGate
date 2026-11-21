
package com.researchconnect.dto;

import java.time.Instant;
import java.util.UUID;

public record OtpRequestResponse(

        UUID challengeId,

        Instant expiresAt,

        Instant resendAvailableAt

) {
}
