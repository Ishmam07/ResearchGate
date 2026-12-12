import test from 'node:test';
import assert from 'node:assert/strict';

test('Opportunity workflow API wrappers preserve route contracts, session cookies and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'opportunity-test-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };
    return new Response(JSON.stringify(payload), { status: 200, headers: { 'content-type': 'application/json' } });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?opportunity-workflow-contract-test');
    const projectId = 'project-123';
    const opportunityId = 'opportunity-456';
    const applicationId = 'application-789';
    const draft = { affiliationId: 'aff-1', title: 'Opportunity title', summary: 'A sufficiently detailed recruitment summary.', researchArea: 'NLP', projectStage: 'PLANNING', applicationDeadlineAt: '2027-01-01T00:00:00Z', confidentialityLevel: 'STANDARD', visibility: 'CAMPUS', roles: [{ roleName: 'Researcher', openingsTotal: 1, displayOrder: 0, requirements: [] }], requirements: [] };
    const application = { affiliationId: 'aff-2', opportunityRoleId: 'role-1', applicationStatement: 'This application statement is more than thirty characters long.' };

    await researchGateApi.createOpportunityDraft(draft);
    await researchGateApi.createProjectOpportunityDraft(projectId, draft);
    await researchGateApi.getMyOpportunityDraft(opportunityId);
    await researchGateApi.updateMyOpportunityDraft(opportunityId, draft);
    await researchGateApi.publishOpportunityDraft(opportunityId);
    await researchGateApi.getMyOpportunities({ projectId, status: 'OPEN', page: 1, size: 12 });
    await researchGateApi.getMyOpportunity(opportunityId);
    await researchGateApi.updateMyOpportunityStatus(opportunityId, { status: 'PAUSED', expectedVersion: 3 });
    await researchGateApi.searchOpportunities({ keyword: 'speech', researchArea: 'NLP', projectStage: 'PLANNING', page: 2, size: 12 });
    await researchGateApi.getOpportunityDetails(opportunityId);
    await researchGateApi.applyToOpportunity(opportunityId, application);
    await researchGateApi.getMyOpportunityApplications(opportunityId, { status: 'SUBMITTED', page: 0, size: 20 });
    await researchGateApi.updateOpportunityApplicationStatus(opportunityId, applicationId, { status: 'ACCEPTED', decisionNote: 'Relevant experience.' });
    await researchGateApi.getMyApplications({ status: 'UNDER_REVIEW', page: 1, size: 20 });
    await researchGateApi.getReceivedOpportunityApplications({ status: 'SUBMITTED', page: 0, size: 20 });
    await researchGateApi.withdrawOpportunityApplication(applicationId);
    const newRole = { id: null, roleName: 'Data Analyst', description: 'Analyze datasets', responsibilities: 'Prepare reports', openingsTotal: 2, displayOrder: 1, requirements: [] };
    await researchGateApi.addPublishedOpportunityRole(opportunityId, newRole);
    await researchGateApi.updatePublishedOpportunityRoleOpenings(opportunityId, 'role-1', 3);

    const calls = requests.filter(({ url }) => url.pathname.startsWith('/api/v1/') && url.pathname !== '/api/v1/auth/csrf');
    assert.equal(calls.length, 18);
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1, 'shared CSRF token should be cached');

    assert.equal(calls[0].url.pathname, '/api/v1/opportunities/drafts');
    assert.equal(calls[1].url.pathname, `/api/v1/research-projects/${projectId}/opportunities/drafts`);
    assert.equal(calls[2].url.pathname, `/api/v1/opportunities/drafts/${opportunityId}`);
    assert.equal(calls[3].init.method, 'PUT');
    assert.equal(calls[4].init.method, 'POST');
    assert.equal(calls[5].url.pathname, '/api/v1/opportunities/mine');
    assert.equal(calls[5].url.searchParams.get('projectId'), projectId);
    assert.equal(calls[5].url.searchParams.get('status'), 'OPEN');
    assert.equal(calls[6].url.pathname, `/api/v1/opportunities/mine/${opportunityId}`);
    assert.equal(calls[7].init.method, 'PATCH');
    assert.equal(calls[8].url.searchParams.get('keyword'), 'speech');
    assert.equal(calls[9].url.pathname, `/api/v1/opportunities/${opportunityId}`);
    assert.equal(calls[10].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[10].init.body), application);
    assert.equal(calls[11].url.pathname, `/api/v1/opportunities/${opportunityId}/applications`);
    assert.equal(calls[12].init.method, 'PATCH');
    assert.equal(calls[13].url.pathname, '/api/v1/opportunity-applications/me');
    assert.equal(calls[14].url.pathname, '/api/v1/opportunity-applications/received/me');
    assert.equal(calls[14].url.searchParams.get('status'), 'SUBMITTED');
    assert.equal(calls[15].url.pathname, `/api/v1/opportunity-applications/${applicationId}/withdraw`);
    assert.equal(calls[15].init.method, 'POST');
    assert.equal(calls[16].url.pathname, `/api/v1/opportunities/mine/${opportunityId}/roles`);
    assert.equal(calls[16].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[16].init.body), newRole);
    assert.equal(calls[17].url.pathname, `/api/v1/opportunities/mine/${opportunityId}/roles/role-1/openings`);
    assert.equal(calls[17].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(calls[17].init.body), { openingsTotal: 3 });

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'every request must include the session cookie');
      if (init.method && !['GET', 'HEAD', 'OPTIONS'].includes(init.method)) {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'opportunity-test-token', 'every mutating request must include CSRF');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
