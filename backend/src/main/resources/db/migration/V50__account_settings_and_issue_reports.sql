CREATE TABLE account_settings (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    photo TEXT, phone VARCHAR(30), github VARCHAR(300), linkedin VARCHAR(300),
    portfolio VARCHAR(300), skills VARCHAR(1000),
    palette SMALLINT NOT NULL DEFAULT 1, theme VARCHAR(5) NOT NULL DEFAULT 'dark',
    lang VARCHAR(2) NOT NULL DEFAULT 'en',
    compact BOOLEAN NOT NULL DEFAULT FALSE, sidebar BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE issue_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    message VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX issue_reports_user_idx ON issue_reports(user_id, created_at);
