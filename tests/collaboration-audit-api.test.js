import test from 'node:test';
import assert from 'node:assert/strict';

test('Admin collaboration audit history wrapper preserves filters, pagination and session credentials', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'audit-test-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { items: [], page: 0, size: 20, totalElements: 0, totalPages: 0, first: true, last: true };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?collaboration-audit-contract-test');
    const filters = {
      requestType: 'OPPORTUNITY_INVITATION',
      requestId: 'request-123',
      actorUserId: 'actor-456',
      actorUsername: 'reviewer',
      occurredFrom: '2026-12-01T00:00:00Z',
      occurredTo: '2026-12-10T23:59:59Z',
      page: 2,
      size: 15,
    };

    const result = await researchGateApi.getAdminCollaborationRequestAuditHistory(filters);
    assert.equal(result.items.length, 0);

    const request = requests.find(({ url }) => url.pathname === '/api/v1/admin/collaboration-request-audit-events');
    assert.ok(request, 'the collaboration audit endpoint should be called');
    for (const [key, value] of Object.entries(filters)) {
      assert.equal(request.url.searchParams.get(key), String(value));
    }
    assert.equal(request.init.method || 'GET', 'GET');
    assert.equal(request.init.credentials, 'include');
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 0, 'read-only GET must not request a CSRF token');
  } finally {
    globalThis.fetch = originalFetch;
  }
});
