CREATE TABLE IF NOT EXISTS interlocutor_generation_sessions
(
    user_id            UUID                NOT NULL,
    language           language_name       NOT NULL,
    conversation_type  conversation_type   NOT NULL,
    avatar_ids         JSONB               NOT NULL DEFAULT '[]'::jsonb,
    last_accessed_at   TIMESTAMPTZ         NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (user_id, language, conversation_type),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_interlocutor_generation_sessions_last_accessed_at
    ON interlocutor_generation_sessions (last_accessed_at);