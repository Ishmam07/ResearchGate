import test from 'node:test';
import assert from 'node:assert/strict';
import {
  MESSAGING_SUBSCRIPTIONS,
  messagingDestination,
  resolveMessagingWebSocketUrl,
  resolveStompEventName,
} from '../src/realtime-messaging-contract.js';

test('messaging subscriptions cover live messages, typing, receipts, presence and errors', () => {
  assert.deepEqual(MESSAGING_SUBSCRIPTIONS, [
    ['messages', '/user/queue/messages'],
    ['typing', '/user/queue/typing'],
    ['read-receipts', '/user/queue/read-receipts'],
    ['presence', '/user/queue/presence'],
    ['errors', '/user/queue/errors'],
  ]);
});

test('Spring-rewritten user destinations are routed by stable STOMP subscription ids', () => {
  assert.equal(resolveStompEventName({ subscription: 'rg-messages', destination: '/queue/messages-userabc' }), 'message');
  assert.equal(resolveStompEventName({ subscription: 'rg-typing', destination: '/queue/typing-userabc' }), 'typing');
  assert.equal(resolveStompEventName({ subscription: 'rg-read-receipts', destination: '/queue/read-receipts-userabc' }), 'read');
  assert.equal(resolveStompEventName({ subscription: 'rg-presence', destination: '/queue/presence-userabc' }), 'presence');
  assert.equal(resolveStompEventName({ subscription: 'rg-errors', destination: '/queue/errors-userabc' }), 'error');
});

test('messaging WebSocket URL uses secure transport on HTTPS and supports an explicit backend URL', () => {
  const locationLike = { href: 'https://researchgate.example/app', protocol: 'https:', host: 'researchgate.example' };
  assert.equal(resolveMessagingWebSocketUrl(locationLike), 'wss://researchgate.example/ws');
  assert.equal(resolveMessagingWebSocketUrl(locationLike, 'https://api.example/ws'), 'wss://api.example/ws');
  assert.equal(resolveMessagingWebSocketUrl({ href: 'http://localhost:5173/', protocol: 'http:', host: 'localhost:5173' }), 'ws://localhost:5173/ws');
  assert.throws(() => resolveMessagingWebSocketUrl(locationLike, 'ftp://api.example/ws'), /ws:\/\/ or wss:\/\//);
});

test('client send destinations are restricted to the supported conversation actions', () => {
  assert.equal(messagingDestination('4f533482-fc76-4834-84d9-12a1f17eb5b4', 'send'), '/app/messages/4f533482-fc76-4834-84d9-12a1f17eb5b4/send');
  assert.equal(messagingDestination('4f533482-fc76-4834-84d9-12a1f17eb5b4', 'typing'), '/app/messages/4f533482-fc76-4834-84d9-12a1f17eb5b4/typing');
  assert.equal(messagingDestination('4f533482-fc76-4834-84d9-12a1f17eb5b4', 'read'), '/app/messages/4f533482-fc76-4834-84d9-12a1f17eb5b4/read');
  assert.throws(() => messagingDestination('conversation', 'admin'), /supported messaging action/);
});

test('Messages UI uses WebSocket for live writes, typing, read state and preserves per-conversation drafts', async () => {
  const { readFile } = await import('node:fs/promises');
  const { fileURLToPath } = await import('node:url');
  const pagePath = fileURLToPath(new URL('../src/MessagesPage.jsx', import.meta.url));
  const appPath = fileURLToPath(new URL('../src/App.jsx', import.meta.url));
  const controllerPath = fileURLToPath(new URL('../backend/src/main/java/com/researchconnect/controller/DirectMessageWebSocketController.java', import.meta.url));
  const page = await readFile(pagePath, 'utf8');
  const app = await readFile(appPath, 'utf8');
  const controller = await readFile(controllerPath, 'utf8');

  assert.match(page, /sendRealtimeCommand\(selectedId, 'send'/);
  assert.match(page, /sendRealtimeCommand\(selectedId, 'typing'/);
  assert.match(page, /sendRealtimeCommand\(selectedId, 'read'/);
  assert.doesNotMatch(page, /api\.(sendConversationMessage|markConversationRead)\s*\(/);
  assert.match(page, /draftsByConversation\[selectedId\]/);
  assert.match(page, /rgm-typing-indicator/);
  assert.match(page, /syncAfterReconnect/);
  assert.match(page, /if \(selectedId\) sendRealtimeCommand\(selectedId, 'read', \{\}\)/);
  assert.match(page, /Waiting for connection/);
  assert.match(app, /import\('\.\/realtime-messaging\.js'\)/);
  assert.match(app, /connectResearchGateMessaging\(userId\)/);
  assert.match(app, /refreshAfterIncomingMessage/);
  assert.match(app, /getMessageUnreadCount/);
  assert.match(app, /backendMessageUnreadCount/);
  assert.match(app, /DirectMessagesView/);
  assert.match(app, /rg:messaging-message/);
  assert.match(controller, /assertMessagingEligible\(conversation\.otherParticipantUserId\(\)\)/);
  assert.doesNotMatch(app, /import \{ connectResearchGateMessaging \} from '\.\/realtime-messaging\.js'/);
});
