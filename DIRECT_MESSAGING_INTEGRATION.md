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
| Read a conversation's message page | `GET /api/v1/messages/conversations/{conversationId}/messages?page&size` | `getConversationMessages(id, { page, size })` |
| Send a message | `POST /api/v1/messages/conversations/{conversationId}/messages` | `sendConversationMessage(id, content)` |
| Mark a conversation read | `PATCH /api/v1/messages/conversations/{conversationId}/read` | `markConversationRead(id)` |

All authenticated requests use the existing session-cookie client. Mutating requests include the CSRF token.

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
| `direct-messaging-api.test.js` | Frontend route, payload, pagination, session-cookie, and CSRF contract |

Run backend tests from `backend/` with `./mvnw test`. Run frontend tests from the repository root with `npm test`; run the production bundle with `npm run build`.

## Manual smoke-test checklist

### Project-based conversation

- [ ] Project owner opens an active member's one-to-one conversation from the Team panel.
- [ ] Active member opens the owner's conversation from the owner card.
- [ ] Both participants can exchange messages.
- [ ] Conversation and message history remain after browser refresh.
- [ ] New messages update unread state; opening the conversation marks it read.
- [ ] After the owner removes a member, the removed account can no longer read or send in that Project conversation.

### Legacy compatibility

- [ ] An existing eligible accepted-Opportunity application conversation still appears and can be opened.
- [ ] The participants can read existing history and exchange a new message.

### Security checks

- [ ] A non-Student/Faculty role cannot access `/api/v1/messages/**`.
- [ ] Requests without a valid authenticated session are rejected.
- [ ] Mutating requests without valid CSRF protection are rejected.

## Build note

Vite may report that the main JavaScript chunk exceeds its 500 kB advisory threshold. This is a bundle-size warning; it does not mean the production build failed. Route-level lazy-loaded Messages code is emitted as a separate chunk.
