export const MESSAGING_SUBSCRIPTIONS = [
  ['messages', '/user/queue/messages'],
  ['typing', '/user/queue/typing'],
  ['read-receipts', '/user/queue/read-receipts'],
  ['presence', '/user/queue/presence'],
  ['errors', '/user/queue/errors'],
];

const SUBSCRIPTION_EVENTS = {
  'rg-messages': 'message',
  'rg-typing': 'typing',
  'rg-read-receipts': 'read',
  'rg-presence': 'presence',
  'rg-errors': 'error',
};

export function resolveStompEventName(headers = {}) {
  const subscriptionEvent = SUBSCRIPTION_EVENTS[headers.subscription];
  if (subscriptionEvent) return subscriptionEvent;

  // Spring rewrites /user destinations to per-session queue destinations.
  // Keep a fallback for direct broker destinations and test fixtures.
  const destination = headers.destination || '';
  return destination.endsWith('/messages') ? 'message'
    : destination.endsWith('/typing') ? 'typing'
      : destination.endsWith('/read-receipts') ? 'read'
        : destination.endsWith('/presence') ? 'presence' : 'error';
}

export function resolveMessagingWebSocketUrl(locationLike, configuredUrl = '') {
  const url = configuredUrl
    ? new URL(configuredUrl, locationLike.href)
    : new URL('/ws', locationLike.href);
  if (url.protocol === 'http:') url.protocol = 'ws:';
  if (url.protocol === 'https:') url.protocol = 'wss:';
  if (url.protocol !== 'ws:' && url.protocol !== 'wss:') {
    throw new TypeError('The messaging endpoint must use ws:// or wss://.');
  }
  return url.toString();
}

export function messagingDestination(conversationId, action) {
  if (!conversationId || !['send', 'typing', 'read'].includes(action)) {
    throw new TypeError('A conversation id and a supported messaging action are required.');
  }
  return `/app/messages/${conversationId}/${action}`;
}
