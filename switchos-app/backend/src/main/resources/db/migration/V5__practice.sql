CREATE TABLE topic_question (
    release_id   BIGINT NOT NULL,
    topic_slug   TEXT NOT NULL,
    question_id  TEXT NOT NULL,
    position     INT NOT NULL,
    kind         TEXT NOT NULL CHECK (kind IN ('concept', 'scenario', 'design', 'debugging', 'hands_on', 'output')),
    difficulty   TEXT NOT NULL CHECK (difficulty IN ('easy', 'medium', 'hard')),
    prompt       TEXT NOT NULL,
    key_points   JSONB NOT NULL,
    PRIMARY KEY (release_id, topic_slug, question_id),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE topic_learn_guide (
    release_id  BIGINT NOT NULL,
    topic_slug  TEXT NOT NULL,
    focus       TEXT,
    minutes     INT,
    PRIMARY KEY (release_id, topic_slug),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE practice_progress (
    user_id          UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    item_key         TEXT NOT NULL,
    topic_slug       TEXT NOT NULL,
    status           TEXT NOT NULL CHECK (status IN ('attempted', 'solved', 'revise', 'mastered')),
    attempts         INT NOT NULL DEFAULT 0,
    minutes_spent    INT NOT NULL DEFAULT 0,
    note             TEXT,
    review_step      INT NOT NULL DEFAULT 0,
    next_review_on   DATE,
    first_solved_on  DATE,
    updated_at       TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, item_key)
);
CREATE INDEX practice_progress_due ON practice_progress (user_id, next_review_on);

CREATE TABLE practice_event (
    id          BIGSERIAL PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    item_key    TEXT NOT NULL,
    status      TEXT NOT NULL,
    event_date  DATE NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL
);
CREATE INDEX practice_event_user_date ON practice_event (user_id, event_date);

CREATE TABLE resource_progress (
    user_id      UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    resource_id  TEXT NOT NULL,
    done         BOOLEAN NOT NULL DEFAULT false,
    helpful      SMALLINT CHECK (helpful IS NULL OR helpful IN (-1, 1)),
    updated_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, resource_id)
);
