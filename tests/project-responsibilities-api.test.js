import test from 'node:test';
import assert from 'node:assert/strict';

 test('Phase 8.2 responsibility API wrappers use backend routes, payloads, session and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'phase82-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : url.pathname.endsWith('/history') ? [] : { id: 'responsibility-123', status: 'ASSIGNED', version: 0 };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?phase8-responsibility-api-contract-test');
    const projectId = 'project-123';
    const responsibilityId = 'responsibility-456';
    const createPayload = {
      title: 'Bangla speech dataset collection',
      description: 'Collect and curate consented samples.',
      category: 'DATA_COLLECTION',
      assigneeUserId: 'member-789',
      startDate: '2026-12-09',
      dueDate: '2026-12-15',
    };
    const updatePayload = { ...createPayload, expectedVersion: 2 };
    const assignmentPayload = { assigneeUserId: 'member-790', expectedVersion: 3 };
    const decisionPayload = { decision: 'ACCEPTED', comment: 'I accept this responsibility.' };
    const statusPayload = { status: 'IN_PROGRESS', expectedVersion: 1, comment: 'Work started.' };

    await researchGateApi.getProjectResponsibilities(projectId, { status: 'IN_PROGRESS', assigneeId: 'member-789', page: 1, size: 10 });
    await researchGateApi.getProjectResponsibility(projectId, responsibilityId);
    await researchGateApi.createProjectResponsibility(projectId, createPayload);
    await researchGateApi.updateProjectResponsibility(projectId, responsibilityId, updatePayload);
    await researchGateApi.reassignProjectResponsibility(projectId, responsibilityId, assignmentPayload);
    await researchGateApi.decideProjectResponsibility(projectId, responsibilityId, decisionPayload);
    await researchGateApi.updateProjectResponsibilityStatus(projectId, responsibilityId, statusPayload);
    await researchGateApi.cancelProjectResponsibility(projectId, responsibilityId);
    await researchGateApi.getProjectResponsibilityHistory(projectId, responsibilityId);

    const apiCalls = requests.filter(({ url }) => url.pathname !== '/api/v1/auth/csrf');
    assert.equal(apiCalls.length, 9);
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1);

    assert.equal(apiCalls[0].url.pathname, `/api/v1/research-projects/${projectId}/responsibilities`);
    assert.equal(apiCalls[0].url.searchParams.get('status'), 'IN_PROGRESS');
    assert.equal(apiCalls[0].url.searchParams.get('assigneeId'), 'member-789');
    assert.equal(apiCalls[0].url.searchParams.get('page'), '1');
    assert.equal(apiCalls[0].url.searchParams.get('size'), '10');
    assert.equal(apiCalls[1].url.pathname, `/api/v1/research-projects/${projectId}/responsibilities/${responsibilityId}`);
    assert.equal(apiCalls[2].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[2].init.body), createPayload);
    assert.equal(apiCalls[3].init.method, 'PUT');
    assert.deepEqual(JSON.parse(apiCalls[3].init.body), updatePayload);
    assert.equal(apiCalls[4].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(apiCalls[4].init.body), assignmentPayload);
    assert.equal(apiCalls[5].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[5].init.body), decisionPayload);
    assert.equal(apiCalls[6].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(apiCalls[6].init.body), statusPayload);
    assert.equal(apiCalls[7].url.pathname, `/api/v1/research-projects/${projectId}/responsibilities/${responsibilityId}/cancel`);
    assert.equal(apiCalls[7].init.method, 'POST');
    assert.equal(apiCalls[8].url.pathname, `/api/v1/research-projects/${projectId}/responsibilities/${responsibilityId}/history`);

    for (const { init } of apiCalls) {
      assert.equal(init.credentials, 'include', 'backend session cookie must be sent');
      if (init.method !== 'GET') {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'phase82-csrf-token', 'mutations must include CSRF token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
