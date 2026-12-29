import test from 'node:test';
import assert from 'node:assert/strict';

test('Direct Messages API wrappers preserve routes, payloads, pagination, session and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'messages-csrf-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };

    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?direct-messages-api-contract-test');
    const conversationId = 'conversation/123';
    const projectTarget = { projectId: 'project-456', memberUserId: 'member-789' };
    const legacyTarget = { applicationId: 'application-321' };
    const messageContent = 'Hello from the project team.';

    await researchGateApi.startMessageConversation(projectTarget);
    await researchGateApi.startMessageConversation(legacyTarget);
    await researchGateApi.getMessageUnreadCount();
    await researchGateApi.getMessageConversations({ page: 2, size: 15 });
    await researchGateApi.getMessageConversation(conversationId);
    await researchGateApi.getConversationMessages(conversationId, { page: 3, size: 25 });
    await researchGateApi.sendConversationMessage(conversationId, messageContent);
    await researchGateApi.markConversationRead(conversationId);

    const csrfCalls = requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf');
    const apiCalls = requests.filter(({ url }) => url.pathname !== '/api/v1/auth/csrf');

    assert.equal(csrfCalls.length, 1, 'one CSRF token fetch should be reused for mutations');
    assert.equal(apiCalls.length, 8);

    assert.equal(apiCalls[0].url.pathname, '/api/v1/messages/conversations');
    assert.equal(apiCalls[0].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[0].init.body), projectTarget);

    assert.equal(apiCalls[1].url.pathname, '/api/v1/messages/conversations');
    assert.equal(apiCalls[1].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[1].init.body), legacyTarget);

    assert.equal(apiCalls[2].url.pathname, '/api/v1/messages/unread-count');
    assert.equal(apiCalls[2].init.method || 'GET', 'GET');

    assert.equal(apiCalls[3].url.pathname, '/api/v1/messages/conversations');
    assert.equal(apiCalls[3].url.searchParams.get('page'), '2');
    assert.equal(apiCalls[3].url.searchParams.get('size'), '15');

    assert.equal(
      apiCalls[4].url.pathname,
      `/api/v1/messages/conversations/${encodeURIComponent(conversationId)}`,
    );
    assert.equal(apiCalls[4].init.method || 'GET', 'GET');

    assert.equal(
      apiCalls[5].url.pathname,
      `/api/v1/messages/conversations/${encodeURIComponent(conversationId)}/messages`,
    );
    assert.equal(apiCalls[5].url.searchParams.get('page'), '3');
    assert.equal(apiCalls[5].url.searchParams.get('size'), '25');

    assert.equal(
      apiCalls[6].url.pathname,
      `/api/v1/messages/conversations/${encodeURIComponent(conversationId)}/messages`,
    );
    assert.equal(apiCalls[6].init.method, 'POST');
    assert.deepEqual(JSON.parse(apiCalls[6].init.body), { content: messageContent });

    assert.equal(
      apiCalls[7].url.pathname,
      `/api/v1/messages/conversations/${encodeURIComponent(conversationId)}/read`,
    );
    assert.equal(apiCalls[7].init.method, 'PATCH');

    for (const { init } of apiCalls) {
      assert.equal(init.credentials, 'include', 'backend session cookie must be sent');
      if (init.method !== 'GET') {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'messages-csrf-token', 'mutations must include CSRF token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
