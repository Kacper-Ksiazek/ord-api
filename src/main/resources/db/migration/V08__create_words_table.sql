CREATE TABLE IF NOT EXISTS words
(
    id                       UUID PRIMARY KEY         DEFAULT gen_random_uuid(),
    type                     word_type     NOT NULL,
    source_word              varchar(255)  NOT NULL,
    translation              VARCHAR(255)  NOT NULL,
    definition               TEXT                     DEFAULT NULL,
    extra_mark               word_extra_mark          DEFAULT NULL,

    language                 language_name NOT NULL,

    is_bookmarked            BOOLEAN       NOT NULL   DEFAULT FALSE,

    user_id                  UUID          NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    bank_id                  UUID                     DEFAULT NULL REFERENCES banks (id) ON DELETE SET NULL,
    bank_group_id            UUID                     DEFAULT NULL,

    created_at               TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at               TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_words_learning_per_user_language_type
    ON words (user_id, language, lower(source_word), type);

CREATE INDEX idx_words_id_user_id ON words (id, user_id);
CREATE INDEX idx_words_user_language ON words (user_id, language);
CREATE INDEX idx_words_user_created_at ON words (user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS word_progress
(
    id               UUID PRIMARY KEY         DEFAULT gen_random_uuid(),
    word_id          UUID     NOT NULL REFERENCES words (id) ON DELETE CASCADE,
    user_id          UUID     NOT NULL REFERENCES users (id) ON DELETE CASCADE,

    -- Leitner box 0..5, level 5 means the word is mastered.
    mastery_level    SMALLINT NOT NULL        DEFAULT 0,
    correct_count    INTEGER  NOT NULL        DEFAULT 0,
    incorrect_count  INTEGER  NOT NULL        DEFAULT 0,
    last_reviewed_at TIMESTAMP WITH TIME ZONE DEFAULT NULL,
    next_review_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mastered_at      TIMESTAMP WITH TIME ZONE DEFAULT NULL,

    created_at       TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_word_progress_word_user UNIQUE (word_id, user_id),
    CONSTRAINT chk_word_progress_mastery_level_range CHECK (mastery_level BETWEEN 0 AND 5),
    CONSTRAINT chk_word_progress_counts_non_negative CHECK (correct_count >= 0 AND incorrect_count >= 0)
);

CREATE INDEX idx_word_progress_word_id ON word_progress (word_id);
CREATE INDEX idx_word_progress_user_next_review_at ON word_progress (user_id, next_review_at);
CREATE INDEX idx_word_progress_user_mastery_level ON word_progress (user_id, mastery_level);

CREATE TABLE IF NOT EXISTS word_details
(
    id                UUID PRIMARY KEY         DEFAULT gen_random_uuid(),
    word_id           UUID  NOT NULL REFERENCES words (id) ON DELETE CASCADE,

    use_cases         JSONB NOT NULL,
    synonyms          JSONB NOT NULL,
    antonyms          JSONB NOT NULL,
    common_mistakes   JSONB NOT NULL,

    example_sentences JSONB NOT NULL,
    collocations      JSONB NOT NULL,
    pronunciation     JSONB                    DEFAULT NULL,
    grammar           JSONB                    DEFAULT NULL,

    cultural_notes    TEXT                     DEFAULT NULL,
    learning_tips     TEXT                     DEFAULT NULL,

    user_id           UUID  NOT NULL REFERENCES users (id) ON DELETE CASCADE,

    created_at        TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_word_details_word_user UNIQUE (word_id, user_id)
);

CREATE INDEX idx_word_details_word_id ON word_details (word_id);
