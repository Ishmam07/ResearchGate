import test from 'node:test';
import assert from 'node:assert/strict';

test('Notification inbox API preserves paging, unread filtering, session cookies and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    if (url.pathname === '/api/v1/auth/csrf') {
      return new Response(JSON.stringify({
        token: 'notification-test-token',
        headerName: 'X-CSRF-TOKEN',
        parameterName: '_csrf',
      }), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    if (init.method === 'PATCH') return new Response(null, { status: 204 });
    return new Response(JSON.stringify({
      content: [], page: 1, size: 20, totalElements: 26, totalPages: 2,
      first: false, last: true, unreadCount: 4,
    }), { status: 200, headers: { 'content-type': 'application/json' } });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?notification-inbox-contract-test');
    const notificationId = 'notification-123';

    const allPage = await researchGateApi.getNotifications({ page: 1, size: 20 });
    const unreadPage = await researchGateApi.getNotifications({ page: 0, size: 10, unreadOnly: true });
    const unreadCount = await researchGateApi.getNotificationUnreadCount();
    await researchGateApi.markNotificationRead(notificationId);
    await researchGateApi.markAllNotificationsRead();

    const calls = requests.filter(({ url }) =>
      url.pathname.startsWith('/api/v1/') && url.pathname !== '/api/v1/auth/csrf'
    );
    assert.equal(calls.length, 5);
    assert.equal(allPage.totalElements, 26);
    assert.equal(unreadPage.unreadCount, 4);
    assert.equal(unreadCount.unreadCount, 4);

    assert.equal(calls[0].url.pathname, '/api/v1/notifications');
    assert.equal(calls[0].url.searchParams.get('page'), '1');
    assert.equal(calls[0].url.searchParams.get('size'), '20');
    assert.equal(calls[0].url.searchParams.get('unreadOnly'), 'false');
    assert.equal(calls[1].url.searchParams.get('unreadOnly'), 'true');
    assert.equal(calls[2].url.pathname, '/api/v1/notifications/unread-count');
    assert.equal(calls[3].url.pathname, `/api/v1/notifications/${notificationId}/read`);
    assert.equal(calls[3].init.method, 'PATCH');
    assert.equal(calls[4].url.pathname, '/api/v1/notifications/read-all');
    assert.equal(calls[4].init.method, 'PATCH');

    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1,
      'mutating requests should reuse the cached CSRF token');
    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'all notification requests use the authenticated session');
      if (init.method === 'PATCH') {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'notification-test-token');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});
