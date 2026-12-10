import test from 'node:test';
import assert from 'node:assert/strict';

test('Opportunity invitation API wrappers preserve routes, payloads, session cookies and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'invitation-test-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?opportunity-invitations-contract-test');
    const opportunityId = 'opportunity-123';
    const invitationId = 'invitation-456';
    const createPayload = {
      inviteeUserId: 'researcher-789',
      opportunityRoleId: 'role-234',
      invitationMessage: 'Your experience matches this research role.',
    };

    await researchGateApi.createOpportunityInvitation(opportunityId, createPayload);
    await researchGateApi.getMyOpportunityInvitations({ status: 'PENDING', page: 1, size: 12 });
    await researchGateApi.getMyOpportunityInvitation(invitationId);
    await researchGateApi.getOpportunityInvitations(opportunityId, { status: 'ACCEPTED', page: 0, size: 30 });
    await researchGateApi.decideOpportunityInvitation(invitationId, 'ACCEPTED');
    await researchGateApi.cancelOpportunityInvitation(opportunityId, invitationId);

    const calls = requests.filter(({ url }) => url.pathname.startsWith('/api/v1/') && url.pathname !== '/api/v1/auth/csrf');
    assert.equal(calls.length, 6);
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1, 'the shared CSRF token should be cached');

    assert.equal(calls[0].url.pathname, `/api/v1/opportunities/${opportunityId}/invitations`);
    assert.equal(calls[0].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[0].init.body), createPayload);

    assert.equal(calls[1].url.pathname, '/api/v1/opportunity-invitations/me');
    assert.equal(calls[1].url.searchParams.get('status'), 'PENDING');
    assert.equal(calls[1].url.searchParams.get('page'), '1');
    assert.equal(calls[1].url.searchParams.get('size'), '12');

    assert.equal(calls[2].url.pathname, `/api/v1/opportunity-invitations/me/${invitationId}`);
    assert.equal(calls[3].url.pathname, `/api/v1/opportunities/${opportunityId}/invitations`);
    assert.equal(calls[3].url.searchParams.get('status'), 'ACCEPTED');
    assert.equal(calls[3].url.searchParams.get('size'), '30');

    assert.equal(calls[4].url.pathname, `/api/v1/opportunity-invitations/${invitationId}/decision`);
    assert.equal(calls[4].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[4].init.body), { status: 'ACCEPTED' });

    assert.equal(calls[5].url.pathname, `/api/v1/opportunities/${opportunityId}/invitations/${invitationId}/cancel`);
    assert.equal(calls[5].init.method, 'POST');

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'every request must include the session cookie');
      if (init.method && !['GET', 'HEAD', 'OPTIONS'].includes(init.method)) {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'invitation-test-token', 'every mutating request must include CSRF');
        if (init.body !== undefined) assert.equal(init.headers['Content-Type'], 'application/json');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
