import test from 'node:test';
import assert from 'node:assert/strict';

test('Phase 8.1 project team and invitation API wrappers use controller routes, payloads, session and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'phase8-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?phase8-team-api-contract-test');
    const projectId = 'project-123';
    const invitationId = 'invitation-456';
    const memberId = 'member-789';
    const invitationPayload = { inviteeUserId: 'user-321', invitationMessage: 'Join our research team.' };

    await researchGateApi.getSharedResearchProjects({ status: 'ACTIVE', query: 'Bangla NLP', page: 0, size: 12 });
    await researchGateApi.getProjectTeam(projectId);
    await researchGateApi.createProjectInvitation(projectId, invitationPayload);
    await researchGateApi.getMyProjectInvitations({ status: 'PENDING', page: 1, size: 10 });
    await researchGateApi.decideProjectInvitation(invitationId, 'ACCEPTED');
    await researchGateApi.getProjectInvitations(projectId, { status: 'PENDING', page: 0, size: 30 });
    await researchGateApi.cancelProjectInvitation(projectId, invitationId);
    await researchGateApi.getSentProjectInvitations({ status: 'PENDING', page: 0, size: 20 });
    await researchGateApi.removeProjectMember(projectId, memberId);

    const apiCalls = requests.filter(({ url }) => url.pathname !== '/api/v1/auth/csrf');
    assert.equal(apiCalls.length, 9);
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1);

    assert.equal(apiCalls[0].url.pathname, '/api/v1/research-projects/shared');
    assert.equal(apiCalls[0].url.searchParams.get('status'), 'ACTIVE');
    assert.equal(apiCalls[0].url.searchParams.get('query'), 'Bangla NLP');
    assert.equal(apiCalls[1].url.pathname, `/api/v1/research-projects/${projectId}/team`);
    assert.equal(apiCalls[2].url.pathname, `/api/v1/research-projects/${projectId}/invitations`);
    assert.equal(apiCalls[2].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[2].init.body), invitationPayload);

    assert.equal(apiCalls[3].url.pathname, '/api/v1/project-invitations/me');
    assert.equal(apiCalls[3].url.searchParams.get('status'), 'PENDING');
    assert.equal(apiCalls[3].url.searchParams.get('page'), '1');
    assert.equal(apiCalls[3].url.searchParams.get('size'), '10');

    assert.equal(apiCalls[4].url.pathname, `/api/v1/project-invitations/${invitationId}/decision`);
    assert.deepEqual(JSON.parse(apiCalls[4].init.body), { status: 'ACCEPTED' });
    assert.equal(apiCalls[5].url.pathname, `/api/v1/research-projects/${projectId}/invitations`);
    assert.equal(apiCalls[5].url.searchParams.get('status'), 'PENDING');
    assert.equal(apiCalls[6].url.pathname, `/api/v1/research-projects/${projectId}/invitations/${invitationId}/cancel`);
    assert.equal(apiCalls[6].init.method, 'POST');
    assert.equal(apiCalls[7].url.pathname, '/api/v1/project-invitations/sent');
    assert.equal(apiCalls[8].url.pathname, `/api/v1/research-projects/${projectId}/members/${memberId}`);
    assert.equal(apiCalls[8].init.method, 'DELETE');

    for (const { init } of apiCalls) {
      assert.equal(init.credentials, 'include', 'backend session cookie must be sent');
      if (init.method !== 'GET') {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'phase8-csrf-token', 'mutations must include CSRF token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
