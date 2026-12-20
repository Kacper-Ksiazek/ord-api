-- Append-only XP ledger. One row per rewarded fact, e.g. a finished game or a mastered word.
-- UNIQUE (kind, source_id) makes every event idempotent: the same source never pays out twice.
CREATE TABLE IF NOT EXISTS activity_events
(
    id         UUID PRIMARY KEY         DEFAULT gen_random_uuid(),

    user_id    UUID                NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    language   language_name       NOT NULL,

    kind       activity_event_kind NOT NULL,
    source_id  UUID                NOT NULL,
    xp         INTEGER             NOT NULL DEFAULT 0 CHECK (xp >= 0),
    metadata   JSONB               NOT NULL DEFAULT '{}'::jsonb,

    -- Calendar day in the user's time zone at the moment of the event.
    local_date DATE                NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_activity_events_kind_source UNIQUE (kind, source_id)
);

CREATE INDEX idx_activity_events_user_language_date ON activity_events (user_id, language, local_date);
CREATE INDEX idx_activity_events_user_language_created_at ON activity_events (user_id, language, created_at DESC);

-- Daily / weekly goals. period_key is computed in the user's time zone, e.g. 2026-11-28 or 2026-W48.
-- The unique key lets "INSERT ... ON CONFLICT DO NOTHING" grant each bonus exactly once per period.
CREATE TABLE IF NOT EXISTS user_achievements
(
    id          UUID PRIMARY KEY         DEFAULT gen_random_uuid(),

    user_id     UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    language    language_name NOT NULL,

    code        VARCHAR(64)   NOT NULL,
    period_key  VARCHAR(16)   NOT NULL,

    unlocked_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_user_achievements_period UNIQUE (user_id, language, code, period_key)
);
