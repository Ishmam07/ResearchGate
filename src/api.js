const API_BASE = '/api/v1';

let csrfState = null;

export class ApiError extends Error {
  constructor(message, status, payload = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.payload = payload;
    this.code = payload?.code || null;
    this.errors = payload?.errors || [];
    this.retryAt = payload?.retryAt || null;
  }
}

async function readPayload(response) {
  if (response.status === 204) return null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json') || contentType.includes('application/problem+json')) {
    try {
      return await response.json();
    } catch {
      return null;
    }
  }
  const text = await response.text().catch(() => '');
  return text ? { detail: text } : null;
}

function errorMessage(payload, status) {
  if (payload?.detail) return payload.detail;
  if (payload?.message) return payload.message;
  if (status === 400) return 'Some submitted information is invalid. Review the fields and try again.';
  if (status === 401) return 'Your session or credentials are not valid. Please sign in again.';
  if (status === 403) return 'You do not have permission to perform this action.';
  if (status === 404) return 'The requested resource was not found.';
  if (status === 409) return 'This action conflicts with the current status of this record.';
  if (status === 413) return 'The selected file is too large.';
  if (status === 415) return 'This file format is not supported.';
  if (status === 429) return 'Too many attempts. Please wait before trying again.';
  if (status >= 500) return 'The server could not complete the request. Please try again later.';
  return 'The request could not be completed.';
}

export async function getCsrfToken({ force = false } = {}) {
  if (csrfState && !force) return csrfState;

  const response = await fetch(`${API_BASE}/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
    headers: { Accept: 'application/json' },
  });
  const payload = await readPayload(response);

  if (!response.ok || !payload?.token || !payload?.headerName) {
    throw new ApiError(errorMessage(payload, response.status), response.status, payload);
  }

  csrfState = {
    token: payload.token,
    headerName: payload.headerName,
    parameterName: payload.parameterName,
  };
  return csrfState;
}

export function clearCsrfToken() {
  csrfState = null;
}

export async function apiRequest(path, { method = 'GET', body, headers = {}, csrf = true, bodyType = 'json' } = {}) {
  const upperMethod = method.toUpperCase();
  const requestHeaders = { Accept: 'application/json', ...headers };
  let requestBody;

  if (body !== undefined) {
    if (bodyType === 'formData') {
      requestBody = body;
      // The browser must set the multipart boundary itself.
    } else if (bodyType === 'raw') {
      requestBody = body;
    } else {
      requestHeaders['Content-Type'] = 'application/json';
      requestBody = JSON.stringify(body);
    }
  }

  if (csrf && !['GET', 'HEAD', 'OPTIONS'].includes(upperMethod)) {
    const csrfData = await getCsrfToken();
    requestHeaders[csrfData.headerName] = csrfData.token;
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method: upperMethod,
    credentials: 'include',
    headers: requestHeaders,
    body: requestBody,
  });
  const payload = await readPayload(response);

  if (!response.ok) {
    throw new ApiError(errorMessage(payload, response.status), response.status, payload);
  }

  return payload;
}

async function apiBlobRequest(path) {
  const response = await fetch(`${API_BASE}${path}`, {
    method: 'GET',
    credentials: 'include',
    headers: { Accept: 'image/jpeg, image/png' },
  });

  if (!response.ok) {
    const payload = await readPayload(response);
    throw new ApiError(errorMessage(payload, response.status), response.status, payload);
  }

  const blob = await response.blob();
  const contentType = response.headers.get('content-type') || blob.type || 'application/octet-stream';
  return new Blob([blob], { type: contentType });
}

function queryString(params = {}) {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value));
  });
  const value = search.toString();
  return value ? `?${value}` : '';
}

export const researchGateApi = {
  // Authentication and account lifecycle
  requestSignupOtp: (email) => apiRequest('/auth/signup/otp/request', {
    method: 'POST', body: { email },
  }),
  verifySignupOtp: (challengeId, otp) => apiRequest('/auth/signup/otp/verify', {
    method: 'POST', body: { challengeId, otp },
  }),
  completeSignup: (signupToken, username, password) => apiRequest('/auth/signup/complete', {
    method: 'POST', body: { signupToken, username, password },
  }),
  login: async (username, password) => {
    const result = await apiRequest('/auth/login', {
      method: 'POST', body: { username, password },
    });
    // Login rotates the session id and clears the previous CSRF token.
    clearCsrfToken();
    await getCsrfToken({ force: true });
    return result;
  },
  logout: async () => {
    const result = await apiRequest('/auth/logout', { method: 'POST' });
    clearCsrfToken();
    return result;
  },
  requestPasswordResetOtp: (email) => apiRequest('/auth/password-reset/otp/request', {
    method: 'POST', body: { email },
  }),
  verifyPasswordResetOtp: (email, otp) => apiRequest('/auth/password-reset/otp/verify', {
    method: 'POST', body: { email, otp },
  }),
  completePasswordReset: (passwordResetToken, newPassword) => apiRequest('/auth/password-reset/complete', {
    method: 'POST', body: { passwordResetToken, newPassword },
  }),

  // Researcher profile and availability
  getAccountSettings: () => apiRequest('/account/settings'),
  saveAccountSettings: (body) => apiRequest('/account/settings', { method: 'PUT', body }),
  reportIssue: (message) => apiRequest('/account/issues', { method: 'POST', body: { message } }),
  getMyProfile: () => apiRequest('/profiles/me'),
  createMyProfile: (profile) => apiRequest('/profiles/me', {
    method: 'POST', body: profile,
  }),
  updateMyProfile: (profile) => apiRequest('/profiles/me', {
    method: 'PUT', body: profile,
  }),
  getMyAvailability: () => apiRequest('/profiles/me/availability'),
  updateMyAvailability: (availability) => apiRequest('/profiles/me/availability', {
    method: 'PUT', body: availability,
  }),
  updateMyProfileVisibility: (visibility) => apiRequest('/profiles/me/visibility', {
    method: 'PUT', body: { visibility },
  }),

  // Affiliation details and private ID-card submission
  getMyAffiliations: () => apiRequest('/profiles/me/affiliations'),
  updateMyAffiliation: (affiliationId, changes) => apiRequest(`/profiles/me/affiliations/${encodeURIComponent(affiliationId)}`, {
    method: 'PUT', body: changes,
  }),
  uploadAffiliationVerificationDocument: (affiliationId, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return apiRequest(`/profiles/me/affiliations/${encodeURIComponent(affiliationId)}/verification-document`, {
      method: 'POST', body: formData, bodyType: 'formData',
    });
  },

  // Authenticated researcher discovery
  // Personal saved researchers and opportunities.
  getSavedItems: ({ page = 0, size = 50 } = {}) => apiRequest(`/saved-items${queryString({ page, size })}`),

  // Authenticated in-app notification inbox.
  getNotifications: ({ page = 0, size = 20, unreadOnly = false } = {}) =>
    apiRequest(`/notifications${queryString({ page, size, unreadOnly })}`),
  getNotificationUnreadCount: () => apiRequest('/notifications/unread-count'),
  markNotificationRead: (notificationId) =>
    apiRequest(`/notifications/${encodeURIComponent(notificationId)}/read`, { method: 'PATCH' }),
  markAllNotificationsRead: () => apiRequest('/notifications/read-all', { method: 'PATCH' }),
  createSavedItem: (itemType, itemId) => apiRequest('/saved-items', {
    method: 'POST', body: { itemType, itemId },
  }),
  deleteSavedItem: (savedItemId) => apiRequest(`/saved-items/${encodeURIComponent(savedItemId)}`, {
    method: 'DELETE',
  }),

  searchResearchers: (params = {}) => apiRequest(`/researchers${queryString(params)}`),
  getResearcherDetails: (researcherUserId) => apiRequest(`/researchers/${encodeURIComponent(researcherUserId)}`),

  // Research Project Workspace (Phase 7)
  getMyResearchProjects: ({ status, query, page = 0, size = 12 } = {}) =>
    apiRequest(`/research-projects${queryString({ status, query, page, size })}`),
  getSharedResearchProjects: ({ status, query, page = 0, size = 12 } = {}) =>
    apiRequest(`/research-projects/shared${queryString({ status, query, page, size })}`),
  getMyResearchProject: (projectId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}`),
  createResearchProject: (project) => apiRequest('/research-projects', {
    method: 'POST', body: project,
  }),
  updateResearchProject: (projectId, project) => apiRequest(`/research-projects/${encodeURIComponent(projectId)}`, {
    method: 'PUT', body: project,
  }),
  updateResearchProjectStatus: (projectId, update) => apiRequest(`/research-projects/${encodeURIComponent(projectId)}/status`, {
    method: 'PATCH', body: update,
  }),
  createResearchProjectMilestone: (projectId, milestone) => apiRequest(`/research-projects/${encodeURIComponent(projectId)}/milestones`, {
    method: 'POST', body: milestone,
  }),
  updateResearchProjectMilestone: (projectId, milestoneId, milestone) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/milestones/${encodeURIComponent(milestoneId)}`, {
      method: 'PUT', body: milestone,
    }),

  // Project team membership and invitations (Phase 8.1)
  getProjectTeam: (projectId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/team`),
  createProjectInvitation: (projectId, invitation) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/invitations`, {
      method: 'POST', body: invitation,
    }),
  getMyProjectInvitations: ({ status, page = 0, size = 20 } = {}) =>
    apiRequest(`/project-invitations/me${queryString({ status, page, size })}`),
  decideProjectInvitation: (invitationId, status) =>
    apiRequest(`/project-invitations/${encodeURIComponent(invitationId)}/decision`, {
      method: 'POST', body: { status },
    }),
  getProjectInvitations: (projectId, { status, page = 0, size = 20 } = {}) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/invitations${queryString({ status, page, size })}`),
  cancelProjectInvitation: (projectId, invitationId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/invitations/${encodeURIComponent(invitationId)}/cancel`, {
      method: 'POST',
    }),
  getSentProjectInvitations: ({ status, page = 0, size = 20 } = {}) =>
    apiRequest(`/project-invitations/sent${queryString({ status, page, size })}`),
  removeProjectMember: (projectId, memberId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/members/${encodeURIComponent(memberId)}`, {
      method: 'DELETE',
    }),

  // Project responsibilities (Phase 8.2)
  getProjectResponsibilities: (projectId, { status, assigneeId, page = 0, size = 20 } = {}) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities${queryString({ status, assigneeId, page, size })}`),
  getProjectResponsibility: (projectId, responsibilityId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}`),
  createProjectResponsibility: (projectId, responsibility) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities`, {
      method: 'POST', body: responsibility,
    }),
  updateProjectResponsibility: (projectId, responsibilityId, responsibility) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}`, {
      method: 'PUT', body: responsibility,
    }),
  reassignProjectResponsibility: (projectId, responsibilityId, assignment) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}/assignee`, {
      method: 'PATCH', body: assignment,
    }),
  decideProjectResponsibility: (projectId, responsibilityId, decision) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}/decision`, {
      method: 'POST', body: decision,
    }),
  updateProjectResponsibilityStatus: (projectId, responsibilityId, update) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}/status`, {
      method: 'PATCH', body: update,
    }),
  cancelProjectResponsibility: (projectId, responsibilityId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}/cancel`, {
      method: 'POST',
    }),
  getProjectResponsibilityHistory: (projectId, responsibilityId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/responsibilities/${encodeURIComponent(responsibilityId)}/history`),

  // Project tasks (Phase 8.3)
  getProjectTasks: (projectId, { status, priority, assigneeId, responsibilityId, milestoneId, page = 0, size = 20 } = {}) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks${queryString({ status, priority, assigneeId, responsibilityId, milestoneId, page, size })}`),
  getProjectTask: (projectId, taskId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}`),
  createProjectTask: (projectId, task) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks`, { method: 'POST', body: task }),
  updateProjectTask: (projectId, taskId, task) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}`, { method: 'PUT', body: task }),
  reassignProjectTask: (projectId, taskId, assignment) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/assignee`, { method: 'PATCH', body: assignment }),
  updateProjectTaskStatus: (projectId, taskId, update) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/status`, { method: 'PATCH', body: update }),
  getProjectTaskHistory: (projectId, taskId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/history`),
  getProjectTaskSubmissions: (projectId, taskId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/submissions`),
  submitProjectTaskProgress: (projectId, taskId, submission) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/submissions`, { method: 'POST', body: submission }),
  reviewProjectTaskSubmission: (projectId, taskId, submissionId, review) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/tasks/${encodeURIComponent(taskId)}/submissions/${encodeURIComponent(submissionId)}/review`, { method: 'POST', body: review }),
  updateProjectMemberTaskReviewRole: (projectId, membershipId, taskReviewRole) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/members/${encodeURIComponent(membershipId)}/task-review-role`, { method: 'PATCH', body: { taskReviewRole } }),

  // Project contribution ledger (Phase 8.4)
  getProjectContributionSummary: (projectId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/summary`),
  getProjectContributions: (projectId, { status, category, contributorId, page = 0, size = 20 } = {}) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions${queryString({ status, category, contributorId, page, size })}`),
  getProjectContribution: (projectId, contributionId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/${encodeURIComponent(contributionId)}`),
  createProjectContribution: (projectId, contribution) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions`, { method: 'POST', body: contribution }),
  updateProjectContribution: (projectId, contributionId, contribution) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/${encodeURIComponent(contributionId)}`, { method: 'PUT', body: contribution }),
  reviewProjectContribution: (projectId, contributionId, review) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/${encodeURIComponent(contributionId)}/review`, { method: 'POST', body: review }),
  disputeProjectContribution: (projectId, contributionId, dispute) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/${encodeURIComponent(contributionId)}/dispute`, { method: 'POST', body: dispute }),
  getProjectContributionHistory: (projectId, contributionId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/contributions/${encodeURIComponent(contributionId)}/history`),

  // Project working agreements (Phase 8.5)
  getProjectWorkingAgreement: (projectId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreement`),
  getProjectWorkingAgreementVersions: (projectId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/versions`),
  createProjectWorkingAgreement: (projectId, agreement) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements`, { method: 'POST', body: agreement }),
  updateProjectWorkingAgreement: (projectId, agreementId, agreement) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/${encodeURIComponent(agreementId)}`, { method: 'PUT', body: agreement }),
  publishProjectWorkingAgreement: (projectId, agreementId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/${encodeURIComponent(agreementId)}/publish`, { method: 'POST' }),
  acknowledgeProjectWorkingAgreement: (projectId, agreementId, acknowledgement) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/${encodeURIComponent(agreementId)}/acknowledgement`, { method: 'POST', body: acknowledgement }),
  getProjectWorkingAgreementAcknowledgements: (projectId, agreementId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/${encodeURIComponent(agreementId)}/acknowledgements`),
  getProjectWorkingAgreementAcknowledgementHistory: (projectId, agreementId) =>
    apiRequest(`/research-projects/${encodeURIComponent(projectId)}/working-agreements/${encodeURIComponent(agreementId)}/acknowledgement-history`),

  // Direct Messages (legacy accepted applications + active Project membership)
  startMessageConversation: (target) => apiRequest('/messages/conversations', {
    method: 'POST', body: target,
  }),
  getMessageUnreadCount: () => apiRequest('/messages/unread-count'),
  getMessageConversations: ({ page = 0, size = 20 } = {}) =>
    apiRequest(`/messages/conversations${queryString({ page, size })}`),
  getMessageConversation: (conversationId) =>
    apiRequest(`/messages/conversations/${encodeURIComponent(conversationId)}`),
  getConversationMessages: (conversationId, { page = 0, size = 50 } = {}) =>
    apiRequest(`/messages/conversations/${encodeURIComponent(conversationId)}/messages${queryString({ page, size })}`),
  sendConversationMessage: (conversationId, content) =>
    apiRequest(`/messages/conversations/${encodeURIComponent(conversationId)}/messages`, {
      method: 'POST', body: { content },
    }),
  markConversationRead: (conversationId) =>
    apiRequest(`/messages/conversations/${encodeURIComponent(conversationId)}/read`, {
      method: 'PATCH',
    }),

  // Opportunity recruitment and collaboration workflow
  createOpportunityDraft: (draft) => apiRequest('/opportunities/drafts', {
    method: 'POST', body: draft,
  }),
  createProjectOpportunityDraft: (projectId, draft) => apiRequest(
    `/research-projects/${encodeURIComponent(projectId)}/opportunities/drafts`,
    { method: 'POST', body: draft }
  ),
  getMyOpportunityDraft: (opportunityId) => apiRequest(`/opportunities/drafts/${encodeURIComponent(opportunityId)}`),
  updateMyOpportunityDraft: (opportunityId, draft) => apiRequest(`/opportunities/drafts/${encodeURIComponent(opportunityId)}`, {
    method: 'PUT', body: draft,
  }),
  publishOpportunityDraft: (opportunityId) => apiRequest(`/opportunities/drafts/${encodeURIComponent(opportunityId)}/publish`, {
    method: 'POST',
  }),
  getMyOpportunities: ({ projectId, status, page = 0, size = 12 } = {}) =>
    apiRequest(`/opportunities/mine${queryString({ projectId, status, page, size })}`),
  getMyOpportunity: (opportunityId) => apiRequest(`/opportunities/mine/${encodeURIComponent(opportunityId)}`),
  updateMyOpportunityStatus: (opportunityId, update) => apiRequest(`/opportunities/mine/${encodeURIComponent(opportunityId)}/status`, {
    method: 'PATCH', body: update,
  }),
  addPublishedOpportunityRole: (opportunityId, role) => apiRequest(`/opportunities/mine/${encodeURIComponent(opportunityId)}/roles`, {
    method: 'POST', body: role,
  }),
  updatePublishedOpportunityRoleOpenings: (opportunityId, roleId, openingsTotal) => apiRequest(
    `/opportunities/mine/${encodeURIComponent(opportunityId)}/roles/${encodeURIComponent(roleId)}/openings`,
    { method: 'PATCH', body: { openingsTotal } }
  ),
  searchOpportunities: ({ keyword, researchArea, projectStage, page = 0, size = 12 } = {}) =>
    apiRequest(`/opportunities${queryString({ keyword, researchArea, projectStage, page, size })}`),
  getOpportunityDetails: (opportunityId) => apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}`),
  applyToOpportunity: (opportunityId, application) => apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/applications`, {
    method: 'POST', body: application,
  }),
  getMyOpportunityApplications: (opportunityId, { status, page = 0, size = 20 } = {}) =>
    apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/applications${queryString({ status, page, size })}`),
  updateOpportunityApplicationStatus: (opportunityId, applicationId, update) =>
    apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/applications/${encodeURIComponent(applicationId)}/status`, {
      method: 'PATCH', body: update,
    }),
  getMyApplications: ({ status, page = 0, size = 20 } = {}) =>
    apiRequest(`/opportunity-applications/me${queryString({ status, page, size })}`),
  getReceivedOpportunityApplications: ({ status, page = 0, size = 20 } = {}) =>
    apiRequest(`/opportunity-applications/received/me${queryString({ status, page, size })}`),
  withdrawOpportunityApplication: (applicationId) =>
    apiRequest(`/opportunity-applications/${encodeURIComponent(applicationId)}/withdraw`, { method: 'POST' }),

  // Opportunity invitations (owner-issued, role-specific recruitment)
  createOpportunityInvitation: (opportunityId, invitation) =>
    apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/invitations`, {
      method: 'POST', body: invitation,
    }),
  getMyOpportunityInvitations: ({ status, page = 0, size = 20 } = {}) =>
    apiRequest(`/opportunity-invitations/me${queryString({ status, page, size })}`),
  getMyOpportunityInvitation: (invitationId) =>
    apiRequest(`/opportunity-invitations/me/${encodeURIComponent(invitationId)}`),
  getOpportunityInvitations: (opportunityId, { status, page = 0, size = 20 } = {}) =>
    apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/invitations${queryString({ status, page, size })}`),
  decideOpportunityInvitation: (invitationId, status) =>
    apiRequest(`/opportunity-invitations/${encodeURIComponent(invitationId)}/decision`, {
      method: 'POST', body: { status },
    }),
  cancelOpportunityInvitation: (opportunityId, invitationId) =>
    apiRequest(`/opportunities/${encodeURIComponent(opportunityId)}/invitations/${encodeURIComponent(invitationId)}/cancel`, {
      method: 'POST',
    }),

  // Admin-only Student/Faculty and separate Admin directories
  getAdminUserDirectory: ({ accountType, query, accountStatus, verificationStatus, page = 0, size = 20 } = {}) => apiRequest(`/admin/users${queryString({ accountType, query, accountStatus, verificationStatus, page, size })}`),
  getAdminMonitoringOverview: () => apiRequest(`/admin/monitoring/overview`),
  getAdminUserDetails: (userId) => apiRequest(`/admin/users/${encodeURIComponent(userId)}`),
  getAdminAdministratorDirectory: ({ query, accountStatus, page = 0, size = 20 } = {}) => apiRequest(`/admin/administrators${queryString({ query, accountStatus, page, size })}`),
  deactivateAdminUser: (userId, confirmation, reason) => apiRequest(`/admin/users/${encodeURIComponent(userId)}/deactivation`, {
    method: 'PUT', body: { confirmation, reason },
  }),
  reactivateAdminUser: (userId, confirmation, reason) => apiRequest(`/admin/users/${encodeURIComponent(userId)}/reactivation`, {
    method: 'PUT', body: { confirmation, reason },
  }),
  pseudonymizeAdminUser: (userId, confirmation, reason) => apiRequest(`/admin/users/${encodeURIComponent(userId)}`, {
    method: 'DELETE', body: { confirmation, reason },
  }),
  getAdminAccountLifecycleAuditHistory: (userId, { page = 0, size = 20 } = {}) => apiRequest(`/admin/users/${encodeURIComponent(userId)}/lifecycle-audit-events${queryString({ page, size })}`),

  // Admin-only affiliation verification
  getAdminAffiliationQueue: ({ page = 0, size = 20 } = {}) => apiRequest(`/admin/affiliation-verifications${queryString({ page, size })}`),
  getAdminVerificationDocument: (verificationRecordId) => apiBlobRequest(`/admin/affiliation-verifications/${encodeURIComponent(verificationRecordId)}/document`),
  decideAdminAffiliationVerification: (verificationRecordId, decision, reason) => apiRequest(`/admin/affiliation-verifications/${encodeURIComponent(verificationRecordId)}/decision`, {
    method: 'PUT', body: { decision, reason },
  }),
  getAdminVerificationAudit: (verificationRecordId, { page = 0, size = 20 } = {}) => apiRequest(`/admin/affiliation-verifications/${encodeURIComponent(verificationRecordId)}/audit-events${queryString({ page, size })}`),

  // Read-only, Admin-only collaboration request audit history.
  getAdminCollaborationRequestAuditHistory: ({ requestType, requestId, actorUserId, actorUsername, occurredFrom, occurredTo, page = 0, size = 20 } = {}) =>
    apiRequest(`/admin/collaboration-request-audit-events${queryString({ requestType, requestId, actorUserId, actorUsername, occurredFrom, occurredTo, page, size })}`),

  // Admin-only opportunity moderation. All actions require a reason and create an immutable audit event.
  getAdminOpportunityModerationQueue: ({ moderationStatus, query, page = 0, size = 20 } = {}) =>
    apiRequest(`/admin/opportunities${queryString({ moderationStatus, query, page, size })}`),
  moderateAdminOpportunity: (opportunityId, action, reason) => apiRequest(`/admin/opportunities/${encodeURIComponent(opportunityId)}/moderation`, {
    method: 'PATCH', body: { action, reason },
  }),
  getAdminOpportunityModerationAuditHistory: (opportunityId, { page = 0, size = 20 } = {}) =>
    apiRequest(`/admin/opportunities/${encodeURIComponent(opportunityId)}/moderation-audit-events${queryString({ page, size })}`),
};
