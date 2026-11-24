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
    try { return await response.json(); } catch { return null; }
  }
  const text = await response.text().catch(() => '');
  return text ? { detail: text } : null;
}

function errorMessage(payload, status) {
  if (payload?.detail) return payload.detail;
  if (payload?.message) return payload.message;
  if (status === 401) return 'Your session or credentials are not valid. Please sign in again.';
  if (status === 403) return 'This request was not accepted. Refresh the page and try again.';
  if (status === 404) return 'The requested resource was not found.';
  if (status === 409) return 'This action conflicts with an existing account or record.';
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

export async function apiRequest(path, { method = 'GET', body, headers = {}, csrf = true } = {}) {
  const upperMethod = method.toUpperCase();
  const requestHeaders = { Accept: 'application/json', ...headers };

  if (body !== undefined) requestHeaders['Content-Type'] = 'application/json';

  if (csrf && !['GET', 'HEAD', 'OPTIONS'].includes(upperMethod)) {
    const csrfData = await getCsrfToken();
    requestHeaders[csrfData.headerName] = csrfData.token;
  }

  const response = await fetch(`${API_BASE}${path}`, {
    method: upperMethod,
    credentials: 'include',
    headers: requestHeaders,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const payload = await readPayload(response);

  if (!response.ok) {
    throw new ApiError(errorMessage(payload, response.status), response.status, payload);
  }

  return payload;
}

export const researchGateApi = {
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
};
