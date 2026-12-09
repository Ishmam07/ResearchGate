import test from 'node:test';
import assert from 'node:assert/strict';

test('Phase 8.3–8.5 project task, contribution and agreement wrappers preserve endpoint, payload, session and CSRF contracts', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'phase835-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : url.pathname.endsWith('/history') ? [] : { accepted: true };
    return new Response(JSON.stringify(payload), { status: 200, headers: { 'content-type': 'application/json' } });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?phase8-3-5-api-contract-test');
    const projectId = 'project-123';
    const taskId = 'task-456';
    const contributionId = 'contribution-789';
    const agreementId = 'agreement-111';
    const taskPayload = { title: 'Collect Bangla speech samples', description: 'Collect consented samples.', assigneeUserId: 'member-1', priority: 'HIGH', startDate: '2026-12-10', dueDate: '2026-12-15' };
    const taskUpdate = { status: 'IN_PROGRESS', blockedReason: null, expectedVersion: 2 };
    const contributionPayload = { category: 'DATA_COLLECTION', title: 'Collected pilot samples', description: 'Collected and documented a consented pilot dataset.', contributionDate: '2026-12-09', evidenceReference: 'dataset-log-01' };
    const contributionReview = { status: 'ACKNOWLEDGED', reviewComment: 'Verified.', expectedVersion: 1 };
    const agreementDraft = { title: 'Project working agreement', content: 'Members will communicate progress weekly and document all research decisions.' };
    const agreementUpdate = { ...agreementDraft, expectedVersion: 1 };
    const acknowledgement = { status: 'ACKNOWLEDGED', comment: null };

    await researchGateApi.getProjectTasks(projectId, { status: 'TODO', priority: 'HIGH', assigneeId: 'member-1', page: 1, size: 10 });
    await researchGateApi.getProjectTask(projectId, taskId);
    await researchGateApi.createProjectTask(projectId, taskPayload);
    await researchGateApi.updateProjectTask(projectId, taskId, { ...taskPayload, expectedVersion: 2 });
    await researchGateApi.reassignProjectTask(projectId, taskId, { assigneeUserId: 'member-2', expectedVersion: 2 });
    await researchGateApi.updateProjectTaskStatus(projectId, taskId, taskUpdate);
    await researchGateApi.getProjectTaskHistory(projectId, taskId);

    await researchGateApi.getProjectContributionSummary(projectId);
    await researchGateApi.getProjectContributions(projectId, { status: 'SUBMITTED', category: 'DATA_COLLECTION', contributorId: 'member-1', page: 0, size: 10 });
    await researchGateApi.getProjectContribution(projectId, contributionId);
    await researchGateApi.createProjectContribution(projectId, contributionPayload);
    await researchGateApi.updateProjectContribution(projectId, contributionId, { ...contributionPayload, expectedVersion: 1 });
    await researchGateApi.reviewProjectContribution(projectId, contributionId, contributionReview);
    await researchGateApi.disputeProjectContribution(projectId, contributionId, { reason: 'The decision omitted the attached evidence.', expectedVersion: 2 });
    await researchGateApi.getProjectContributionHistory(projectId, contributionId);

    await researchGateApi.getProjectWorkingAgreement(projectId);
    await researchGateApi.getProjectWorkingAgreementVersions(projectId);
    await researchGateApi.createProjectWorkingAgreement(projectId, agreementDraft);
    await researchGateApi.updateProjectWorkingAgreement(projectId, agreementId, agreementUpdate);
    await researchGateApi.publishProjectWorkingAgreement(projectId, agreementId);
    await researchGateApi.acknowledgeProjectWorkingAgreement(projectId, agreementId, acknowledgement);
    await researchGateApi.getProjectWorkingAgreementAcknowledgements(projectId, agreementId);
    await researchGateApi.getProjectWorkingAgreementAcknowledgementHistory(projectId, agreementId);

    const calls = requests.filter(({ url }) => url.pathname !== '/api/v1/auth/csrf');
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1);
    assert.equal(calls.length, 23);
    assert.equal(calls[0].url.pathname, `/api/v1/research-projects/${projectId}/tasks`);
    assert.equal(calls[0].url.searchParams.get('status'), 'TODO');
    assert.equal(calls[0].url.searchParams.get('priority'), 'HIGH');
    assert.equal(calls[0].url.searchParams.get('assigneeId'), 'member-1');
    assert.equal(calls[2].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[2].init.body), taskPayload);
    assert.equal(calls[5].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(calls[5].init.body), taskUpdate);
    assert.equal(calls[7].url.pathname, `/api/v1/research-projects/${projectId}/contributions/summary`);
    assert.equal(calls[8].url.searchParams.get('category'), 'DATA_COLLECTION');
    assert.equal(calls[10].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[10].init.body), contributionPayload);
    assert.equal(calls[12].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[12].init.body), contributionReview);
    assert.equal(calls[15].url.pathname, `/api/v1/research-projects/${projectId}/working-agreement`);
    assert.equal(calls[17].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[17].init.body), agreementDraft);
    assert.equal(calls[20].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[20].init.body), acknowledgement);

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include');
      if (init.method && !['GET', 'HEAD', 'OPTIONS'].includes(init.method)) {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'phase835-csrf-token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
