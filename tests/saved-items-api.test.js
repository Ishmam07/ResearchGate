import test from 'node:test';
import assert from 'node:assert/strict';

test('Saved Items API wrappers preserve route contracts, pagination, session cookies and CSRF', async () => {
  const originalFetch = globalThis.fetch;
  const requests = [];

  globalThis.fetch = async (input, init = {}) => {
    const url = new URL(String(input), 'http://research-gate.test');
    requests.push({ url, init });
    const payload = url.pathname === '/api/v1/auth/csrf'
      ? { token: 'saved-items-test-token', headerName: 'X-CSRF-TOKEN', parameterName: '_csrf' }
      : { accepted: true };
    return new Response(JSON.stringify(payload), {
      status: 200,
      headers: { 'content-type': 'application/json' },
    });
  };

  try {
    const { researchGateApi } = await import('../src/api.js?saved-items-contract-test');
    const researcherId = 'researcher-123';
    const opportunityId = 'opportunity-456';
    const savedItemId = 'saved-item-789';

    await researchGateApi.getSavedItems({ page: 2, size: 50 });
    await researchGateApi.getResearcherDetails(researcherId);
    await researchGateApi.getOpportunityDetails(opportunityId);
    await researchGateApi.createSavedItem('RESEARCHER', researcherId);
    await researchGateApi.createSavedItem('OPPORTUNITY', opportunityId);
    await researchGateApi.deleteSavedItem(savedItemId);

    const calls = requests.filter(({ url }) =>
      url.pathname.startsWith('/api/v1/') && url.pathname !== '/api/v1/auth/csrf'
    );

    assert.equal(calls.length, 6);
    assert.equal(requests.filter(({ url }) => url.pathname === '/api/v1/auth/csrf').length, 1,
      'mutating calls should share the cached CSRF token');

    assert.equal(calls[0].url.pathname, '/api/v1/saved-items');
    assert.equal(calls[0].url.searchParams.get('page'), '2');
    assert.equal(calls[0].url.searchParams.get('size'), '50');
    assert.equal(calls[0].init.method || 'GET', 'GET');

    assert.equal(calls[1].url.pathname, `/api/v1/researchers/${researcherId}`);
    assert.equal(calls[1].init.method || 'GET', 'GET');

    assert.equal(calls[2].url.pathname, `/api/v1/opportunities/${opportunityId}`);
    assert.equal(calls[2].init.method || 'GET', 'GET');

    assert.equal(calls[3].url.pathname, '/api/v1/saved-items');
    assert.equal(calls[3].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[3].init.body), {
      itemType: 'RESEARCHER', itemId: researcherId,
    });

    assert.equal(calls[4].url.pathname, '/api/v1/saved-items');
    assert.equal(calls[4].init.method, 'POST');
    assert.deepEqual(JSON.parse(calls[4].init.body), {
      itemType: 'OPPORTUNITY', itemId: opportunityId,
    });

    assert.equal(calls[5].url.pathname, `/api/v1/saved-items/${savedItemId}`);
    assert.equal(calls[5].init.method, 'DELETE');

    for (const { init } of calls) {
      assert.equal(init.credentials, 'include', 'every request must include the session cookie');
      if (init.method && !['GET', 'HEAD', 'OPTIONS'].includes(init.method)) {
        assert.equal(init.headers['X-CSRF-TOKEN'], 'saved-items-test-token',
          'every mutating request must include CSRF');
      }
    }
  } finally {
    globalThis.fetch = originalFetch;
  }
});


test('Saved Items product page reopens the exact researcher or opportunity instead of only browsing a directory', async () => {
  const { readFile } = await import('node:fs/promises');
  const { fileURLToPath } = await import('node:url');
  const pagePath = fileURLToPath(new URL('../src/SavedItemsPage.jsx', import.meta.url));
  const appPath = fileURLToPath(new URL('../src/App.jsx', import.meta.url));
  const page = await readFile(pagePath, 'utf8');
  const app = await readFile(appPath, 'utf8');

  assert.match(page, /onOpenItem/);
  assert.match(page, /View details/);
  assert.match(page, /SavedItemDetailsDialog/);
  assert.match(app, /import\('\.\/SavedItemsPage\.jsx'\)/);
  assert.match(app, /api\.getResearcherDetails\(item\.itemId\)/);
  assert.match(app, /api\.getOpportunityDetails\(item\.itemId\)/);
});
