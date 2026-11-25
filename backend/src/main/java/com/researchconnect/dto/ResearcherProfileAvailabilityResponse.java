package com.researchconnect.dto;

import java.util.List;

public record ResearcherProfileAvailabilityResponse(

        String availabilityTimezone,

        List<ResearcherProfileAvailabilitySlotResponse> slots

) {
}