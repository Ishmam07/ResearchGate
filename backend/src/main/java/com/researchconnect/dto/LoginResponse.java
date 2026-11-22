
package com.researchconnect.dto;

import java.util.List;
import java.util.UUID;

public record LoginResponse(

        String message,

        UUID userId,

        String username,

        List<String> roles

) {
}
