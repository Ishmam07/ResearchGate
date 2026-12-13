import test from 'node:test';
import assert from 'node:assert/strict';

test('Admin opportunity moderation API preserves filters, reason payload, session and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    if (url.pathname === '/api/v1/auth/csrf') {
      return new Response(JSON.stringify({
        token: 'moderation-test-token',
        headerName: 'X-CSRF-TOKEN',
        parameterName: '_csrf',
      }), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    if (init.method === 'PATCH') {
      return new Response(JSON.stringify({
        opportunityId: 'opportunity-123',
        moderationStatus: 'HIDDEN',
        opportunityStatus: 'OPEN',
      }), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    return new Response(JSON.stringify({
      items: [], page: 0, size: 20, totalElements: 0, totalPages: 0, first: true, last: true,
    }), { status: 200, headers: { 'content-type': 'application/json' } });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?admin-opportunity-moderation-contract-test');
    const opportunityId = 'opportunity-123';
    const queue = await researchGateApi.getAdminOpportunityModerationQueue({
      moderationStatus: 'HIDDEN', query: 'machine learning', page: 2, size: 20,
    });
    const updated = await researchGateApi.moderateAdminOpportunity(
      opportunityId, 'HIDE', 'The listing contains unsupported research claims.'
    );
    const history = await researchGateApi.getAdminOpportunityModerationAuditHistory(
      opportunityId, { page: 1, size: 10 }
    );

    const calls = requests.filter(({ url }) => url.pathname.startsWith('/api/v1/')
      && url.pathname !== '/api/v1/auth/csrf');
    assert.equal(calls.length, 3);
    assert.equal(queue.totalElements, 0);
    assert.equal(updated.moderationStatus, 'HIDDEN');
    assert.equal(history.totalElements, 0);

    assert.equal(calls[0].url.pathname, '/api/v1/admin/opportunities');
    assert.equal(calls[0].url.searchParams.get('moderationStatus'), 'HIDDEN');
    assert.equal(calls[0].url.searchParams.get('query'), 'machine learning');
    assert.equal(calls[0].url.searchParams.get('page'), '2');

    assert.equal(calls[1].url.pathname, `/api/v1/admin/opportunities/${opportunityId}/moderation`);
    assert.equal(calls[1].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(calls[1].init.body), {
      action: 'HIDE', reason: 'The listing contains unsupported research claims.',
    });

    assert.equal(calls[2].url.pathname,
      `/api/v1/admin/opportunities/${opportunityId}/moderation-audit-events`);
    assert.equal(calls[2].url.searchParams.get('page'), '1');
    assert.equal(calls[2].url.searchParams.get('size'), '10');

    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1,
      'Mutating requests should retrieve and reuse the CSRF token.');
    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'Admin requests must use the authenticated session.');
    }
    assert.equal(calls[1].init.headers['X-CSRF-TOKEN'], 'moderation-test-token');
  } finally {
    globalThis.fetch = originalFetch;
  }
});
