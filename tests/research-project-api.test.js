import test from 'node:test';
import assert from 'node:assert/strict';

test('Research Project API wrappers use the expected routes, payloads, session and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'test-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?research-project-api-contract-test');
    const projectId = 'project-123';
    const milestoneId = 'milestone-456';
    const createPayload = {
      affiliationId: 'affiliation-uuid',
      sourceOpportunityId: 'source-opportunity-uuid',
      title: 'Research project title',
      researchGoal: 'Study a research question.',
      researchArea: 'Natural Language Processing',
      projectStage: 'IDEA',
      targetStartDate: '2027-01-01',
      targetEndDate: '2027-06-30',
    };
    const updatePayload = {
      title: 'Updated research project title',
      researchGoal: 'Updated research goal.',
      researchArea: 'Natural Language Processing',
      projectStage: 'PLANNING',
      targetStartDate: '2027-01-01',
      targetEndDate: '2027-06-30',
      expectedVersion: 2,
    };
    const statusPayload = { status: 'ACTIVE', expectedVersion: 3 };
    const createMilestonePayload = { title: 'Literature review', description: 'Review recent papers.', dueDate: '2027-02-01', displayOrder: 0 };
    const updateMilestonePayload = { ...createMilestonePayload, status: 'COMPLETED', expectedVersion: 1 };

    await researchGateApi.getMyResearchProjects({ status: 'ACTIVE', query: 'language model', page: 2, size: 12 });
    await researchGateApi.getMyResearchProject(projectId);
    await researchGateApi.createResearchProject(createPayload);
    await researchGateApi.updateResearchProject(projectId, updatePayload);
    await researchGateApi.updateResearchProjectStatus(projectId, statusPayload);
    await researchGateApi.createResearchProjectMilestone(projectId, createMilestonePayload);
    await researchGateApi.updateResearchProjectMilestone(projectId, milestoneId, updateMilestonePayload);

    const calls = requests.filter(({ url }) => url.pathname.startsWith('/api/v1/research-projects'));
    assert.equal(calls.length, 7, 'all seven Project Workspace endpoints should be called');
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1, 'CSRF token should be cached and reused');

    assert.equal(calls[0].init.method, 'GET');
    assert.equal(calls[0].url.pathname, '/api/v1/research-projects');
    assert.equal(calls[0].url.searchParams.get('status'), 'ACTIVE');
    assert.equal(calls[0].url.searchParams.get('query'), 'language model');
    assert.equal(calls[0].url.searchParams.get('page'), '2');
    assert.equal(calls[0].url.searchParams.get('size'), '12');

    assert.equal(calls[1].url.pathname, `/api/v1/research-projects/${projectId}`);
    assert.equal(calls[2].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[2].init.body), createPayload);
    assert.equal(calls[3].init.method, 'PUT');
    assert.deepEqual(JSON.parse(calls[3].init.body), updatePayload);
    assert.equal(calls[4].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(calls[4].init.body), statusPayload);
    assert.equal(calls[5].init.method, 'POST');
    assert.equal(calls[5].url.pathname, `/api/v1/research-projects/${projectId}/milestones`);
    assert.deepEqual(JSON.parse(calls[5].init.body), createMilestonePayload);
    assert.equal(calls[6].init.method, 'PUT');
    assert.equal(calls[6].url.pathname, `/api/v1/research-projects/${projectId}/milestones/${milestoneId}`);
    assert.deepEqual(JSON.parse(calls[6].init.body), updateMilestonePayload);

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'backend session cookie must be sent');
      if (init.method !== 'GET') {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'test-csrf-token', 'mutating request must include CSRF header');
        assert.equal(init.headers['Content-Type'], 'application/json');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
