-- =========================================================
-- V38: EXTEND DIRECT MESSAGING TO ACTIVE PROJECT MEMBERS
-- Preserves V35 accepted-application conversations.
-- Project conversations reuse the same message/history tables.
-- =========================================================

ALTER TABLE direct_message_conversations
    ALTER COLUMN application_id DROP NOT NULL;

ALTER TABLE direct_message_conversations
    ADD COLUMN project_id UUID;

ALTER TABLE direct_message_conversations
    ADD CONSTRAINT fk_dm_conversation_project_owner
        FOREIGN KEY (project_id, owner_user_id)
        REFERENCES research_projects (id, owner_user_id)
        ON DELETE RESTRICT,
    ADD CONSTRAINT ck_dm_conversation_exactly_one_context
        CHECK (
            (application_id IS NOT NULL AND project_id IS NULL)
            OR
            (application_id IS NULL AND project_id IS NOT NULL)
        );

-- One owner/member conversation per Project. application_id remains unique
-- under the existing V35 constraint; PostgreSQL permits multiple NULLs.
CREATE UNIQUE INDEX uq_dm_conversation_project_member
    ON direct_message_conversations (project_id, applicant_user_id)
    WHERE project_id IS NOT NULL;

CREATE INDEX idx_dm_conversations_project_recent
    ON direct_message_conversations (project_id, last_message_at DESC, id DESC)
    WHERE project_id IS NOT NULL;

COMMENT ON TABLE direct_message_conversations IS
    'Private one-to-one threads. Legacy threads belong to an accepted Opportunity application; Project threads belong to the Project owner and an ACTIVE Project member.';

COMMENT ON COLUMN direct_message_conversations.project_id IS
    'NULL for legacy application conversations; set for owner-to-active-member Project conversations. applicant_user_id stores the Project member user ID for Project threads.';


-- Redact message text when the existing Admin account lifecycle flow
-- pseudonymizes a user. This keeps the privacy behavior transactional
-- without coupling the Messages module to the later Notification Inbox PR.
CREATE OR REPLACE FUNCTION redact_direct_messages_after_account_pseudonymization()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.account_status = 'DELETED'
       AND OLD.account_status IS DISTINCT FROM NEW.account_status THEN
        UPDATE direct_messages
        SET content = 'Message content redacted after account pseudonymization.'
        WHERE sender_user_id = NEW.id;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_redact_direct_messages_after_account_pseudonymization
AFTER UPDATE OF account_status ON users
FOR EACH ROW
WHEN (OLD.account_status IS DISTINCT FROM NEW.account_status
      AND NEW.account_status = 'DELETED')
EXECUTE FUNCTION redact_direct_messages_after_account_pseudonymization();
