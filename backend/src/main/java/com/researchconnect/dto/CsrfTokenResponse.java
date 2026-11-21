
package com.researchconnect.dto;

public record CsrfTokenResponse(
        String token,
        String headerName,
        String parameterName
) {
}
