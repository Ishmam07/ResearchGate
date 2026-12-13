import test from 'node:test';
import assert from 'node:assert/strict';
import { getNotificationArrivalDecision } from '../src/notification-arrival.js';

const oldNotification = { id: 'old-id', createdAt: '2026-12-12T10:00:00Z' };

test('first authenticated inbox check establishes a baseline without showing a popup', () => {
  const result = getNotificationArrivalDecision(oldNotification, null);
  assert.equal(result.notification, null);
  assert.deepEqual(result.marker, oldNotification);
});

test('first login shows one prompt when the inbox already contains unread notifications', () => {
  const result = getNotificationArrivalDecision(oldNotification, null, undefined, true);
  assert.equal(result.notification, oldNotification);
  assert.deepEqual(result.marker, oldNotification);
});

test('a newer notification after the previous login produces one arrival prompt', () => {
  const latest = { id: 'new-id', createdAt: '2026-12-12T10:01:00Z' };
  const result = getNotificationArrivalDecision(latest, oldNotification);
  assert.equal(result.notification, latest);
  assert.deepEqual(result.marker, latest);
});

test('the same latest notification does not produce the prompt again', () => {
  const result = getNotificationArrivalDecision(oldNotification, oldNotification);
  assert.equal(result.notification, null);
  assert.deepEqual(result.marker, oldNotification);
});

test('an older out-of-order inbox response cannot move the notification marker backwards', () => {
  const older = { id: 'older-id', createdAt: '2026-12-12T09:59:00Z' };
  const result = getNotificationArrivalDecision(older, oldNotification);
  assert.equal(result.notification, null);
  assert.deepEqual(result.marker, oldNotification);
});


test('an empty first inbox check still records a watermark for the first later notification', () => {
  const baseline = getNotificationArrivalDecision(null, null, '2026-12-12T10:00:00Z');
  assert.equal(baseline.notification, null);
  assert.deepEqual(baseline.marker, { id: null, createdAt: '2026-12-12T10:00:00Z' });

  const latest = { id: 'first-new-id', createdAt: '2026-12-12T10:01:00Z' };
  const arrival = getNotificationArrivalDecision(latest, baseline.marker);
  assert.equal(arrival.notification, latest);
  assert.deepEqual(arrival.marker, latest);

  const sameTick = { id: 'same-tick-id', createdAt: baseline.marker.createdAt };
  const sameTickArrival = getNotificationArrivalDecision(sameTick, baseline.marker);
  assert.equal(sameTickArrival.notification, sameTick);
});
