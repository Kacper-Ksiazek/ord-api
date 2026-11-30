CREATE TABLE IF NOT EXISTS ai_explanations
(
    id          UUID PRIMARY KEY,
    user_id     UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,

    phrase      VARCHAR(255)  NOT NULL,
    language    language_name NOT NULL,
    explanation TEXT          NOT NULL,

    -- Follow-up texts live in one JSONB map keyed by follow-up action name.
    follow_ups  JSONB         NOT NULL                 DEFAULT '{}'::jsonb,
    kind        VARCHAR(32)                            DEFAULT NULL,
    emoji       VARCHAR(32)                            DEFAULT NULL,

    created_at  TIMESTAMP WITH TIME ZONE               DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP WITH TIME ZONE               DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ai_explanations_kind CHECK (kind IS NULL OR kind IN ('WORD_OR_PHRASE', 'GRAMMAR_OR_CONCEPT'))
);

CREATE INDEX idx_ai_explanations_user_created_at ON ai_explanations (user_id, created_at DESC);
