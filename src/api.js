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
  searchResearchers: (params = {}) => apiRequest(`/researchers${queryString(params)}`),

  // Research Project Workspace (Phase 7)
  getMyResearchProjects: ({ status, query, page = 0, size = 12 } = {}) =>
    apiRequest(`/research-projects${queryString({ status, query, page, size })}`),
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
};
