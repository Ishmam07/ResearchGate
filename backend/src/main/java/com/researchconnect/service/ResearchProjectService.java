
package com.researchconnect.service;

import com.researchconnect.dto.ProjectMilestoneCreateRequest;
import com.researchconnect.dto.ProjectMilestoneResponse;
import com.researchconnect.dto.ProjectMilestoneUpdateRequest;
import com.researchconnect.dto.ResearchProjectCreateRequest;
import com.researchconnect.dto.ResearchProjectPageResponse;
import com.researchconnect.dto.ResearchProjectResponse;
import com.researchconnect.dto.ResearchProjectStatusUpdateRequest;
import com.researchconnect.dto.ResearchProjectUpdateRequest;
import com.researchconnect.enums.ResearchProjectStatus;

import java.util.UUID;

public interface ResearchProjectService {

    ResearchProjectResponse createProject(
            UUID authenticatedUserId,
            ResearchProjectCreateRequest request
    );

    ResearchProjectPageResponse listMyProjects(
            UUID authenticatedUserId,
            ResearchProjectStatus status,
            String query,
            int page,
            int size
    );

    ResearchProjectResponse getMyProject(
            UUID authenticatedUserId,
            UUID projectId
    );

    ResearchProjectPageResponse listSharedProjects(
            UUID authenticatedUserId,
            ResearchProjectStatus status,
            String query,
            int page,
            int size
    );

    ResearchProjectResponse updateProject(
            UUID authenticatedUserId,
            UUID projectId,
            ResearchProjectUpdateRequest request
    );

    ResearchProjectResponse updateProjectStatus(
            UUID authenticatedUserId,
            UUID projectId,
            ResearchProjectStatusUpdateRequest request
    );

    ProjectMilestoneResponse createMilestone(
            UUID authenticatedUserId,
            UUID projectId,
            ProjectMilestoneCreateRequest request
    );

    ProjectMilestoneResponse updateMilestone(
            UUID authenticatedUserId,
            UUID projectId,
            UUID milestoneId,
            ProjectMilestoneUpdateRequest request
    );
}
