# Direct Messaging — Integration and Smoke-Test Guide

## Scope

Direct Messaging supports private one-to-one conversations through two entry paths:

- **Project membership:** an active Project owner or active team member can open a thread with the other participant.
- **Legacy Opportunity application:** existing accepted-application conversations remain supported.

This feature does not implement group chat, attachments, message editing, or public discussion threads.

## API integration table

| Operation | HTTP route | Frontend wrapper |
|---|---|---|
| Start a Project or legacy application conversation | `POST /api/v1/messages/conversations` | `startMessageConversation(target)` |
| List current user's conversations | `GET /api/v1/messages/conversations?page&size` | `getMessageConversations({ page, size })` |
| Global unread message count for the app navigation | `GET /api/v1/messages/unread-count` | `getMessageUnreadCount()` |
| Read a conversation's message page | `GET /api/v1/messages/conversations/{conversationId}/messages?page&size` | `getConversationMessages(id, { page, size })` |
| Send a message (active frontend path) | `STOMP SEND /app/messages/{conversationId}/send` | `sendRealtimeCommand(id, 'send', { clientMessageId, content })` |
| Send a message (legacy REST compatibility) | `POST /api/v1/messages/conversations/{conversationId}/messages` | `sendConversationMessage(id, content)` (not used by the Messages UI) |
| Mark a conversation read (active frontend path) | `STOMP SEND /app/messages/{conversationId}/read` | `sendRealtimeCommand(id, 'read', {})` |
| Mark read (legacy REST compatibility) | `PATCH /api/v1/messages/conversations/{conversationId}/read` | `markConversationRead(id)` (not used by the Messages UI) |

Conversation creation, listing and paginated history HTTP requests use the existing session-cookie client. The product-facing `src/MessagesPage.jsx` performs all live state changes—send, typing and mark-read—over STOMP. `App.jsx` refreshes the global unread count on message/read events, socket reconnect, page changes, focus/visibility and a 30-second safety poll; opening a conversation makes the count decrease as messages are marked read. The Messages UI does not fall back to REST writes while the socket is reconnecting. Once the connection returns, it synchronizes persisted history and read state. The WebSocket handshake reuses the authenticated HTTP session cookie; the server enforces the authenticated researcher principal and per-conversation service authorization on every STOMP action.

## Access and security rules

- `/api/v1/messages/**` is restricted to authenticated Student and Faculty roles.
- Project-based threads are scoped to the Project owner and the selected active member.
- The service revalidates active membership when listing, reading, or sending in a Project conversation; removing a member must revoke further access.
- Legacy accepted-application conversation support is retained while Project membership threads are added.
- Message content and conversation history are private; this feature does not expose Project messages publicly.

## Automated test coverage

| Test | Responsibility |
|---|---|
| `DirectMessageServiceImplTest` | Direct-message service unit rules |
| `DirectMessageServiceIntegrationTest` | Application-based conversation persistence and access integration |
| `ProjectDirectMessageServiceIntegrationTest` | Project-membership conversation access, membership removal, and account pseudonymization integration |
| `direct-messaging-api.test.js` | REST conversation/history/unread-count routes, payload, pagination, session-cookie, and CSRF contract |
| `DirectMessagingInboundChannelInterceptorTest` | Session authentication, Student/Faculty role and current eligibility, allowed user queues and conversation-scoped SEND destinations |
| `DirectMessageWebSocketControllerTest` | Persisted message fan-out/acknowledgement, typing events, read receipts and presence snapshot authorization |
| `DirectMessagePresenceRegistryTest` | Multi-tab online presence remains online until the final session disconnects |
| `DirectMessageServiceIntegrationTest` | Persistence, accepted-application access and recipient eligibility revocation |
| `realtime-messaging.test.js` | STOMP subscription routing, secure endpoint resolution and allowed conversation destinations |

Run backend tests from `backend/` with `./mvnw test`. Run frontend tests from the repository root with `npm test`; run the production bundle with `npm run build`.

## Manual smoke-test checklist

### Project-based conversation

- [ ] Project owner opens an active member's one-to-one conversation from the Team panel.
- [ ] Active member opens the owner's conversation from the owner card.
- [ ] Both participants exchange messages instantly without reloading; the Messages UI sends live messages over STOMP rather than the REST send endpoint.
- [ ] The recipient receives the message while on another authenticated workspace page; opening Messages shows the persisted conversation/history.
- [ ] Conversation and message history remain after browser refresh; older pages still load through REST pagination.
- [ ] New messages update the conversation preview and global Messages unread badge; opening the conversation marks it read and the global unread count decreases after the read event.
- [ ] Typing in one browser shows the animated typing indicator in the other; it clears when typing stops or times out.
- [ ] Online/offline presence updates when the other participant connects/disconnects.
- [ ] Interrupt and restore the network; the client reconnects with backoff/heartbeats and REST history sync recovers messages missed during disconnect.
- [ ] After the owner removes a member, the removed account can no longer read or send in that Project conversation.

### Legacy compatibility

- [ ] An existing eligible accepted-Opportunity application conversation still appears and can be opened.
- [ ] The participants can read existing history and exchange a new message.

### Security checks

- [ ] A non-Student/Faculty role cannot access `/api/v1/messages/**`.
- [ ] Requests without a valid authenticated session are rejected at the `/ws` handshake.
- [ ] Admin, non-Student/Faculty, inactive, locked or affiliation-revoked sessions cannot connect/use messaging destinations.
- [ ] A participant who loses current DIU affiliation cannot receive new live messages from an existing socket.
- [ ] A conversation non-participant cannot SEND, type, mark read or subscribe to another user's queue.
- [ ] REST conversation creation/history endpoints still enforce their session rules; all Messages UI write actions use STOMP and are denied while the WebSocket session is not connected.

## Build note

Vite may report that the main JavaScript chunk exceeds its 500 kB advisory threshold. This is a bundle-size warning; it does not mean the production build failed. Route-level lazy-loaded Messages code is emitted as a separate chunk.


## Real-time delivery update

The live messaging transport is authenticated STOMP over WebSocket at `/ws`, using `@stomp/stompjs`. The app-wide connection is scoped to the logged-in Student/Faculty session and supports immediate message delivery, a persisted-message acknowledgement, typing animation, read receipts, online presence, live unread/conversation updates, heartbeats and exponential automatic reconnect. REST remains for conversation creation/listing, paginated persisted history, older-message pagination and reconnect synchronization; the Messages UI sends new messages over STOMP. The Spring simple broker is in-memory and intended for one backend instance; horizontal scaling requires an external broker relay and shared presence tracking.
