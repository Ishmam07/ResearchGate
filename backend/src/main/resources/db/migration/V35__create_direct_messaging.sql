-- =========================================================
-- V35: DIRECT MESSAGING
-- One-to-one applicant/owner conversations are enabled only
-- after an opportunity application has been accepted.
-- =========================================================

CREATE TABLE direct_message_conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id UUID NOT NULL,
    applicant_user_id UUID NOT NULL,
    owner_user_id UUID NOT NULL,
    last_message_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_dm_conversation_application
        FOREIGN KEY (application_id)
        REFERENCES opportunity_applications(id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_dm_conversation_applicant
        FOREIGN KEY (applicant_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_dm_conversation_owner
        FOREIGN KEY (owner_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,
    CONSTRAINT uq_dm_conversation_application UNIQUE (application_id),
    CONSTRAINT ck_dm_conversation_distinct_participants
        CHECK (applicant_user_id <> owner_user_id),
    CONSTRAINT ck_dm_conversation_version CHECK (version >= 0)
);

CREATE INDEX idx_dm_conversations_applicant_recent
    ON direct_message_conversations(applicant_user_id, last_message_at DESC, id DESC);
CREATE INDEX idx_dm_conversations_owner_recent
    ON direct_message_conversations(owner_user_id, last_message_at DESC, id DESC);

CREATE TABLE direct_messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL,
    sender_user_id UUID NOT NULL,
    content VARCHAR(5000) NOT NULL,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_direct_messages_conversation
        FOREIGN KEY (conversation_id)
        REFERENCES direct_message_conversations(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_direct_messages_sender
        FOREIGN KEY (sender_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,
    CONSTRAINT ck_direct_messages_content
        CHECK (content = btrim(content) AND char_length(content) BETWEEN 1 AND 5000)
);

CREATE INDEX idx_direct_messages_conversation_history
    ON direct_messages(conversation_id, created_at ASC, id ASC);
CREATE INDEX idx_direct_messages_unread
    ON direct_messages(conversation_id, created_at ASC)
    WHERE read_at IS NULL;

COMMENT ON TABLE direct_message_conversations IS
    'One private conversation per accepted opportunity application, shared only by applicant and opportunity owner.';
COMMENT ON TABLE direct_messages IS
    'Persistent one-to-one messages. Access is restricted to the two participants of the accepted application.';
