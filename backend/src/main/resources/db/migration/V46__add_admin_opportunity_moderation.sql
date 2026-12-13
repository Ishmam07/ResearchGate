-- Administrative moderation is deliberately separate from the owner's
-- recruitment lifecycle. Existing opportunities default to VISIBLE.
ALTER TABLE research_opportunities
    ADD COLUMN moderation_status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    ADD COLUMN moderated_at TIMESTAMPTZ,
    ADD COLUMN moderated_by_user_id UUID;

ALTER TABLE research_opportunities
    ADD CONSTRAINT ck_research_opportunities_moderation_status
        CHECK (moderation_status IN ('VISIBLE', 'HIDDEN', 'REMOVED')),
    ADD CONSTRAINT fk_research_opportunities_moderated_by
        FOREIGN KEY (moderated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_research_opportunities_moderation_metadata
        CHECK (
            (moderation_status = 'VISIBLE' AND moderated_at IS NULL AND moderated_by_user_id IS NULL)
            OR
            (moderation_status IN ('HIDDEN', 'REMOVED') AND moderated_at IS NOT NULL AND moderated_by_user_id IS NOT NULL)
        );

CREATE INDEX idx_research_opportunities_moderation_updated
    ON research_opportunities (moderation_status, updated_at DESC, id DESC);

CREATE TABLE opportunity_moderation_audit_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    opportunity_id UUID NOT NULL,
    action VARCHAR(20) NOT NULL,
    from_status VARCHAR(20) NOT NULL,
    to_status VARCHAR(20) NOT NULL,
    actor_user_id UUID NOT NULL,
    actor_username_snapshot VARCHAR(32) NOT NULL,
    reason TEXT NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_opportunity_moderation_audit_opportunity
        FOREIGN KEY (opportunity_id) REFERENCES research_opportunities(id) ON DELETE RESTRICT,
    CONSTRAINT fk_opportunity_moderation_audit_actor
        FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT ck_opportunity_moderation_audit_action
        CHECK (action IN ('HIDE', 'RESTORE', 'REMOVE')),
    CONSTRAINT ck_opportunity_moderation_audit_from_status
        CHECK (from_status IN ('VISIBLE', 'HIDDEN', 'REMOVED')),
    CONSTRAINT ck_opportunity_moderation_audit_to_status
        CHECK (to_status IN ('VISIBLE', 'HIDDEN', 'REMOVED')),
    CONSTRAINT ck_opportunity_moderation_audit_transition
        CHECK (
            (action = 'HIDE' AND from_status = 'VISIBLE' AND to_status = 'HIDDEN')
            OR (action = 'RESTORE' AND from_status = 'HIDDEN' AND to_status = 'VISIBLE')
            OR (action = 'REMOVE' AND from_status IN ('VISIBLE', 'HIDDEN') AND to_status = 'REMOVED')
        ),
    CONSTRAINT ck_opportunity_moderation_audit_reason
        CHECK (char_length(btrim(reason)) BETWEEN 10 AND 1000)
);

CREATE INDEX idx_opportunity_moderation_audit_opportunity_time
    ON opportunity_moderation_audit_events (opportunity_id, occurred_at DESC, id DESC);

-- Enforce immutability at the database boundary as well as through the
-- append-only Spring Data repository surface.
CREATE FUNCTION reject_opportunity_moderation_audit_mutation()
RETURNS trigger
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'Opportunity moderation audit events are append-only';
END;
$$;

CREATE TRIGGER trg_opportunity_moderation_audit_append_only
BEFORE UPDATE OR DELETE ON opportunity_moderation_audit_events
FOR EACH ROW EXECUTE FUNCTION reject_opportunity_moderation_audit_mutation();
