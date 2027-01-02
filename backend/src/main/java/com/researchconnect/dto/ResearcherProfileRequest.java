package com.researchconnect.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ResearcherProfileRequest(

        @NotBlank(message = "Display name is required.")
        @Size(
                max = 120,
                message = "Display name cannot exceed 120 characters."
        )
        String displayName,

        @Size(
                max = 2000,
                message = "Biography cannot exceed 2000 characters."
        )
        String biography,

        @Size(
                max = 20,
                message = "You can add at most 20 fields of interest."
        )
        List<
                @NotBlank(message = "Field of interest cannot be blank.")
                @Size(max = 120, message = "Field of interest cannot exceed 120 characters.")
                        String
                > fieldsOfInterest,

        @Size(
                max = 20,
                message = "You can add at most 20 working areas."
        )
        List<
                @NotBlank(message = "Working area cannot be blank.")
                @Size(max = 120, message = "Working area cannot exceed 120 characters.")
                        String
                > workingAreas,

        @Size(
                max = 20,
                message = "You can add at most 20 skills."
        )
        List<
                @NotBlank(message = "Skill cannot be blank.")
                @Size(max = 120, message = "Skill cannot exceed 120 characters.")
                        String
                > skills,

        @Size(
                max = 20,
                message = "You can add at most 20 research goals."
        )
        List<
                @NotBlank(message = "Research goal cannot be blank.")
                @Size(max = 120, message = "Research goal cannot exceed 120 characters.")
                        String
                > researchGoals,

        @Size(
                max = 20,
                message = "You can add at most 20 research methods."
        )
        List<
                @NotBlank(message = "Research method cannot be blank.")
                @Size(max = 120, message = "Research method cannot exceed 120 characters.")
                        String
                > researchMethods,

        @Size(
                max = 20,
                message = "You can add at most 20 research tools."
        )
        List<
                @NotBlank(message = "Research tool cannot be blank.")
                @Size(max = 120, message = "Research tool cannot exceed 120 characters.")
                        String
                > researchTools,

        @Size(max = 1000, message = "Avatar URL cannot exceed 1000 characters.")
        String avatarUrl

) {
    public ResearcherProfileRequest(String displayName, String biography, List<String> fieldsOfInterest, List<String> workingAreas, List<String> skills, List<String> researchGoals, List<String> researchMethods, List<String> researchTools) {
        this(displayName, biography, fieldsOfInterest, workingAreas, skills, researchGoals, researchMethods, researchTools, null);
    }
}
