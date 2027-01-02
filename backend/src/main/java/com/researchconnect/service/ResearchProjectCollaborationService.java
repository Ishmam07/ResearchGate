package com.researchconnect.service;

import com.researchconnect.dto.*;
import com.researchconnect.enums.*;
import java.util.UUID;

public interface ResearchProjectCollaborationService {
 ProjectResponsibilityResponse createResponsibility(UUID actorId,UUID projectId,ProjectResponsibilityCreateRequest request);
 ProjectResponsibilityPageResponse listResponsibilities(UUID actorId,UUID projectId,ProjectResponsibilityStatus status,UUID assigneeId,int page,int size);
 ProjectResponsibilityResponse getResponsibility(UUID actorId,UUID projectId,UUID responsibilityId);
 ProjectResponsibilityResponse updateResponsibility(UUID actorId,UUID projectId,UUID responsibilityId,ProjectResponsibilityUpdateRequest request);
 ProjectResponsibilityResponse reassignResponsibility(UUID actorId,UUID projectId,UUID responsibilityId,ProjectResponsibilityAssigneeRequest request);
 ProjectResponsibilityResponse decideResponsibility(UUID actorId,UUID projectId,UUID responsibilityId,ProjectResponsibilityDecisionRequest request);
 ProjectResponsibilityResponse updateResponsibilityStatus(UUID actorId,UUID projectId,UUID responsibilityId,ProjectResponsibilityStatusRequest request);
 ProjectResponsibilityResponse cancelResponsibility(UUID actorId,UUID projectId,UUID responsibilityId);
 java.util.List<ProjectResponsibilityEventResponse> responsibilityHistory(UUID actorId,UUID projectId,UUID responsibilityId);
 ProjectTaskResponse createTask(UUID actorId,UUID projectId,ProjectTaskCreateRequest request);
 ProjectTaskPageResponse listTasks(UUID actorId,UUID projectId,ProjectTaskStatus status,ProjectTaskPriority priority,UUID assigneeId,UUID responsibilityId,UUID milestoneId,int page,int size);
 ProjectTaskResponse getTask(UUID actorId,UUID projectId,UUID taskId);
 ProjectTaskResponse updateTask(UUID actorId,UUID projectId,UUID taskId,ProjectTaskUpdateRequest request);
 ProjectTaskResponse reassignTask(UUID actorId,UUID projectId,UUID taskId,ProjectTaskAssigneeRequest request);
 ProjectTaskResponse updateTaskStatus(UUID actorId,UUID projectId,UUID taskId,ProjectTaskStatusRequest request);
 java.util.List<ProjectTaskEventResponse> taskHistory(UUID actorId,UUID projectId,UUID taskId);
 ProjectTaskSubmissionResponse submitTaskProgress(UUID actorId, UUID projectId, UUID taskId, ProjectTaskSubmissionCreateRequest request);
 java.util.List<ProjectTaskSubmissionResponse> taskSubmissions(UUID actorId, UUID projectId, UUID taskId);
 ProjectTaskSubmissionResponse reviewTaskSubmission(UUID actorId, UUID projectId, UUID taskId, UUID submissionId, ProjectTaskReviewRequest request);
 void updateProjectMemberTaskReviewRole(UUID actorId, UUID projectId, UUID memberId, TaskReviewRole role);
 ProjectContributionResponse createContribution(UUID actorId,UUID projectId,ProjectContributionCreateRequest request);
 java.util.List<ProjectContributionContributorSummaryResponse> contributionSummary(UUID actorId,UUID projectId);
 ProjectContributionPageResponse listContributions(UUID actorId,UUID projectId,ProjectContributionStatus status,ProjectContributionCategory category,UUID contributorId,int page,int size);
 ProjectContributionResponse getContribution(UUID actorId,UUID projectId,UUID contributionId);
 ProjectContributionResponse updateContribution(UUID actorId,UUID projectId,UUID contributionId,ProjectContributionUpdateRequest request);
 ProjectContributionResponse reviewContribution(UUID actorId,UUID projectId,UUID contributionId,ProjectContributionReviewRequest request);
 ProjectContributionResponse disputeContribution(UUID actorId,UUID projectId,UUID contributionId,ProjectContributionDisputeRequest request);
 java.util.List<ProjectContributionEventResponse> contributionHistory(UUID actorId,UUID projectId,UUID contributionId);
 ProjectWorkingAgreementResponse getCurrentAgreement(UUID actorId,UUID projectId);
 java.util.List<ProjectWorkingAgreementResponse> listAgreementVersions(UUID actorId,UUID projectId);
 ProjectWorkingAgreementResponse createAgreementDraft(UUID actorId,UUID projectId,ProjectWorkingAgreementDraftRequest request);
 ProjectWorkingAgreementResponse updateAgreementDraft(UUID actorId,UUID projectId,UUID agreementId,ProjectWorkingAgreementUpdateRequest request);
 ProjectWorkingAgreementResponse publishAgreement(UUID actorId,UUID projectId,UUID agreementId);
 ProjectWorkingAgreementAcknowledgementResponse acknowledgeAgreement(UUID actorId,UUID projectId,UUID agreementId,ProjectWorkingAgreementAcknowledgementRequest request);
 ProjectWorkingAgreementAcknowledgementPageResponse listAgreementAcknowledgements(UUID actorId,UUID projectId,UUID agreementId);
 java.util.List<ProjectAgreementAcknowledgementEventResponse> agreementAcknowledgementHistory(UUID actorId,UUID projectId,UUID agreementId);
 void closeOpenWorkForTerminalProject(UUID ownerId,UUID projectId);
 void handleMemberRemoved(UUID ownerId,UUID projectId,UUID removedMemberId);
}
