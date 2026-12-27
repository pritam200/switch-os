CREATE TABLE note (
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    item_key    TEXT NOT NULL,
    topic_slug  TEXT NOT NULL,
    body        TEXT NOT NULL CHECK (char_length(body) BETWEEN 1 AND 4000),
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, item_key)
);
CREATE INDEX note_user_updated ON note (user_id, updated_at DESC);

INSERT INTO note (user_id, item_key, topic_slug, body, created_at, updated_at)
SELECT user_id, item_key, topic_slug, left(note, 4000), updated_at, updated_at
FROM practice_progress WHERE note IS NOT NULL AND btrim(note) <> '';

UPDATE practice_progress SET note = NULL;
