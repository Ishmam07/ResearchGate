import test from 'node:test';
import assert from 'node:assert/strict';

test('Task detail submission, review, and reviewer-role API wrappers preserve session and CSRF contracts', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];
  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'task-review-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : url.pathname.endsWith('/submissions') && (!init.method || init.method === 'GET') ? [] : { accepted: true };
    return new Response(JSON.stringify(payload), { status: 200, headers: { 'content-type': 'application/json' } });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?project-task-review-contract-test');
    const projectId = 'project-123';
    const taskId = 'task-456';
    const submissionId = 'submission-789';
    const submission = { progressPercentage: 75, updateSummary: 'Completed the initial analysis and documented the findings.', evidenceReference: 'https://example.com/research-notes' };
    const review = { decision: 'REQUEST_CHANGES', comment: 'Please include the validation results.' };
    const acknowledge = { decision: 'ACKNOWLEDGE_PROGRESS', comment: 'The partial results look consistent.' };

    await researchGateApi.getProjectTaskSubmissions(projectId, taskId);
    await researchGateApi.submitProjectTaskProgress(projectId, taskId, submission);
    await researchGateApi.reviewProjectTaskSubmission(projectId, taskId, submissionId, review);
    await researchGateApi.reviewProjectTaskSubmission(projectId, taskId, submissionId, acknowledge);
    await researchGateApi.updateProjectMemberTaskReviewRole(projectId, 'member-42', 'SUPERVISOR');

    const calls = requests.filter(({ url }) => url.pathname !== '/api/v1/auth/csrf');
    assert.equal(calls.length, 5);
    assert.equal(calls[0].url.pathname, `/api/v1/research-projects/${projectId}/tasks/${taskId}/submissions`);
    assert.equal(calls[0].init.method, 'GET');
    assert.equal(calls[1].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[1].init.body), submission);
    assert.equal(calls[2].url.pathname, `/api/v1/research-projects/${projectId}/tasks/${taskId}/submissions/${submissionId}/review`);
    assert.deepEqual(JSON.parse(calls[2].init.body), review);
    assert.equal(calls[3].url.pathname, `/api/v1/research-projects/${projectId}/tasks/${taskId}/submissions/${submissionId}/review`);
    assert.deepEqual(JSON.parse(calls[3].init.body), acknowledge);
    assert.equal(calls[4].url.pathname, `/api/v1/research-projects/${projectId}/members/member-42/task-review-role`);
    assert.equal(calls[4].init.method, 'PATCH');
    assert.deepEqual(JSON.parse(calls[4].init.body), { taskReviewRole: 'SUPERVISOR' });
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1);

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include');
      if (init.method && !['GET', 'HEAD', 'OPTIONS'].includes(init.method)) {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'task-review-csrf-token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
