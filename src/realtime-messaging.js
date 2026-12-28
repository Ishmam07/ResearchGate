import { Client, ReconnectionTimeMode, TickerStrategy } from '@stomp/stompjs';
import {
  MESSAGING_SUBSCRIPTIONS,
  messagingDestination,
  resolveMessagingWebSocketUrl,
  resolveStompEventName,
} from './realtime-messaging-contract.js';

let activeConnection = null;

function publishWindowEvent(name, detail) {
  if (typeof window === 'undefined') return;
  window.dispatchEvent(new CustomEvent(`rg:messaging-${name}`, { detail }));
}

function updateConnectionStatus(connection, status) {
  if (connection.status === status) return;
  connection.status = status;
  publishWindowEvent('status', { status });
}

function dispatchIncomingMessage(frame) {
  let payload;
  try {
    payload = frame.body ? JSON.parse(frame.body) : {};
  } catch {
    return;
  }
  publishWindowEvent(resolveStompEventName(frame.headers), payload);
}

export function connectResearchGateMessaging(userId) {
  if (activeConnection) activeConnection.stop();

  const connection = {
    userId,
    client: null,
    status: 'connecting',
    stopping: false,
    stop: () => {},
  };
  const configuredUrl = import.meta.env?.VITE_RESEARCHCONNECT_WS_URL || '';
  const brokerURL = resolveMessagingWebSocketUrl(window.location, configuredUrl);

  const client = new Client({
    brokerURL,
    connectHeaders: { host: new URL(brokerURL).host },
    connectionTimeout: 12000,
    reconnectDelay: 1000,
    reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
    maxReconnectDelay: 30000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    heartbeatStrategy: TickerStrategy.Worker,
    heartbeatToleranceMultiplier: 3,
    discardWebsocketOnCommFailure: true,
    debug: () => {},
    onConnect: () => {
      if (connection.stopping) return;
      updateConnectionStatus(connection, 'connected');

      MESSAGING_SUBSCRIPTIONS.forEach(([id, destination]) => {
        client.subscribe(destination, dispatchIncomingMessage, {
          id: `rg-${id}`,
          ack: 'auto',
        });
      });

      client.publish({
        destination: '/app/messages/presence/sync',
        headers: { 'content-type': 'application/json' },
        body: '{}',
      });
      publishWindowEvent('connected', { userId });
    },
    onWebSocketClose: () => {
      if (!connection.stopping) updateConnectionStatus(connection, 'reconnecting');
    },
    onWebSocketError: () => {
      if (!connection.stopping) updateConnectionStatus(connection, 'reconnecting');
    },
    onHeartbeatLost: () => {
      if (!connection.stopping) updateConnectionStatus(connection, 'reconnecting');
    },
    onStompError: (frame) => {
      const message = frame.body || frame.headers?.message || 'The real-time messaging broker rejected the request.';
      publishWindowEvent('error', { message });
      if (!connection.stopping) updateConnectionStatus(connection, 'reconnecting');
    },
  });

  connection.client = client;
  connection.stop = () => {
    if (connection.stopping) return;
    connection.stopping = true;
    updateConnectionStatus(connection, 'disconnected');
    void client.deactivate().catch(() => {});
  };
  activeConnection = connection;
  client.activate();

  return () => {
    if (activeConnection === connection) activeConnection = null;
    connection.stop();
  };
}

export function getRealtimeMessagingStatus() {
  return activeConnection?.status || 'disconnected';
}

export function syncRealtimeMessagingPresence() {
  const client = activeConnection?.client;
  if (!client?.connected) return false;
  try {
    client.publish({
      destination: '/app/messages/presence/sync',
      headers: { 'content-type': 'application/json' },
      body: '{}',
    });
    return true;
  } catch {
    if (activeConnection) updateConnectionStatus(activeConnection, 'reconnecting');
    return false;
  }
}

export function sendRealtimeCommand(conversationId, action, payload = {}) {
  const client = activeConnection?.client;
  if (!client?.connected || !conversationId) return false;
  try {
    client.publish({
      destination: messagingDestination(conversationId, action),
      headers: { 'content-type': 'application/json' },
      body: JSON.stringify(payload ?? {}),
    });
    return true;
  } catch {
    if (activeConnection) updateConnectionStatus(activeConnection, 'reconnecting');
    return false;
  }
}

export { resolveMessagingWebSocketUrl, resolveStompEventName, messagingDestination } from './realtime-messaging-contract.js';
