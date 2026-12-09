-- =========================================================
-- V36: SAVED ITEMS
-- Prototype supports saving both researchers and opportunities.
-- =========================================================

CREATE TABLE saved_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    item_type VARCHAR(30) NOT NULL,
    opportunity_id UUID,
    researcher_user_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_saved_items_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_items_opportunity
        FOREIGN KEY (opportunity_id) REFERENCES research_opportunities(id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_items_researcher
        FOREIGN KEY (researcher_user_id) REFERENCES researcher_profiles(user_id) ON DELETE CASCADE,
    CONSTRAINT uq_saved_items_user_opportunity UNIQUE (user_id, opportunity_id),
    CONSTRAINT uq_saved_items_user_researcher UNIQUE (user_id, researcher_user_id),
    CONSTRAINT ck_saved_items_type_target CHECK (
        (item_type = 'OPPORTUNITY' AND opportunity_id IS NOT NULL AND researcher_user_id IS NULL)
        OR
        (item_type = 'RESEARCHER' AND researcher_user_id IS NOT NULL AND opportunity_id IS NULL)
    ),
    CONSTRAINT ck_saved_items_not_self CHECK (researcher_user_id IS NULL OR user_id <> researcher_user_id)
);

CREATE INDEX idx_saved_items_user_created
    ON saved_items(user_id, created_at DESC, id DESC);

COMMENT ON TABLE saved_items IS
    'User-owned saved researchers and research opportunities. Visibility is revalidated when the saved list is read.';
