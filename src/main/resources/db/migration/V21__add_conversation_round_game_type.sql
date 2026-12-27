-- PostgreSQL 12+ runs this inside Flyway's transaction. The new value may only be used after that
-- transaction commits, so do not insert CONVERSATION_ROUND rows in this file.
ALTER TYPE game_type ADD VALUE IF NOT EXISTS 'CONVERSATION_ROUND';
