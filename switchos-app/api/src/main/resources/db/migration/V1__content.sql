CREATE TABLE content_release (
    id            BIGSERIAL PRIMARY KEY,
    git_commit    TEXT NOT NULL,
    status        TEXT NOT NULL DEFAULT 'published' CHECK (status IN ('published', 'retired')),
    summary       JSONB NOT NULL DEFAULT '{}'::jsonb,
    published_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE track (
    release_id  BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    slug        TEXT NOT NULL,
    name        TEXT NOT NULL,
    status      TEXT NOT NULL CHECK (status IN ('complete', 'early_access', 'coming_soon', 'draft')),
    variants    JSONB NOT NULL DEFAULT '[]'::jsonb,
    PRIMARY KEY (release_id, slug)
);

CREATE TABLE competency (
    release_id       BIGINT NOT NULL,
    track_slug       TEXT NOT NULL,
    slug             TEXT NOT NULL,
    name             TEXT NOT NULL,
    base_weight      NUMERIC(5, 2) NOT NULL CHECK (base_weight >= 0),
    variant_weights  JSONB NOT NULL DEFAULT '{}'::jsonb,
    target_depth     JSONB NOT NULL DEFAULT '{}'::jsonb,
    PRIMARY KEY (release_id, track_slug, slug),
    FOREIGN KEY (release_id, track_slug) REFERENCES track (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE topic (
    release_id  BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    slug        TEXT NOT NULL,
    title       TEXT NOT NULL,
    hours       NUMERIC(5, 1) NOT NULL CHECK (hours > 0),
    importance  SMALLINT NOT NULL CHECK (importance BETWEEN 1 AND 5),
    PRIMARY KEY (release_id, slug)
);

CREATE TABLE track_topic (
    release_id       BIGINT NOT NULL,
    track_slug       TEXT NOT NULL,
    topic_slug       TEXT NOT NULL,
    competency_slug  TEXT NOT NULL,
    unit             TEXT NOT NULL,
    must_cover       BOOLEAN NOT NULL,
    position         INT NOT NULL,
    PRIMARY KEY (release_id, track_slug, topic_slug),
    FOREIGN KEY (release_id, track_slug, competency_slug) REFERENCES competency (release_id, track_slug, slug) ON DELETE CASCADE,
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE topic_prereq (
    release_id     BIGINT NOT NULL,
    topic_slug     TEXT NOT NULL,
    requires_slug  TEXT NOT NULL,
    PRIMARY KEY (release_id, topic_slug, requires_slug),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE,
    FOREIGN KEY (release_id, requires_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE,
    CHECK (topic_slug <> requires_slug)
);

CREATE TABLE resource (
    release_id     BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    id             TEXT NOT NULL,
    title          TEXT NOT NULL,
    url            TEXT NOT NULL,
    provider       TEXT NOT NULL,
    type           TEXT NOT NULL CHECK (type IN ('video', 'playlist', 'article', 'docs', 'course', 'book', 'problem_set', 'lab', 'repo')),
    language       TEXT NOT NULL DEFAULT 'en',
    free           BOOLEAN NOT NULL,
    price_inr      INT CHECK (price_inr IS NULL OR price_inr >= 0),
    recorded_year  SMALLINT,
    version_tag    TEXT,
    verified       BOOLEAN NOT NULL DEFAULT false,
    last_checked   DATE,
    PRIMARY KEY (release_id, id)
);

CREATE TABLE topic_slot (
    release_id   BIGINT NOT NULL,
    topic_slug   TEXT NOT NULL,
    slot         TEXT NOT NULL CHECK (slot IN ('learn', 'practice', 'revise', 'check')),
    role         TEXT NOT NULL CHECK (role IN ('primary', 'alternate', 'stretch')),
    resource_id  TEXT NOT NULL,
    position     INT NOT NULL,
    PRIMARY KEY (release_id, topic_slug, slot, resource_id),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE,
    FOREIGN KEY (release_id, resource_id) REFERENCES resource (release_id, id) ON DELETE CASCADE
);

CREATE TABLE problem (
    release_id  BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    platform    TEXT NOT NULL,
    problem_id  TEXT NOT NULL,
    title       TEXT NOT NULL,
    url         TEXT NOT NULL,
    difficulty  TEXT CHECK (difficulty IS NULL OR difficulty IN ('easy', 'medium', 'hard')),
    premium     BOOLEAN NOT NULL DEFAULT false,
    verified    BOOLEAN NOT NULL DEFAULT false,
    PRIMARY KEY (release_id, platform, problem_id)
);

CREATE TABLE topic_problem (
    release_id  BIGINT NOT NULL,
    topic_slug  TEXT NOT NULL,
    platform    TEXT NOT NULL,
    problem_id  TEXT NOT NULL,
    role        TEXT NOT NULL CHECK (role IN ('core', 'stretch')),
    position    INT NOT NULL,
    PRIMARY KEY (release_id, topic_slug, platform, problem_id),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE,
    FOREIGN KEY (release_id, platform, problem_id) REFERENCES problem (release_id, platform, problem_id) ON DELETE CASCADE
);

CREATE TABLE revise_card (
    release_id  BIGINT NOT NULL,
    topic_slug  TEXT NOT NULL,
    language    TEXT NOT NULL DEFAULT 'en',
    body        TEXT NOT NULL,
    PRIMARY KEY (release_id, topic_slug, language),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE checkpoint (
    release_id  BIGINT NOT NULL,
    topic_slug  TEXT NOT NULL,
    questions   JSONB NOT NULL,
    PRIMARY KEY (release_id, topic_slug),
    FOREIGN KEY (release_id, topic_slug) REFERENCES topic (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE project_brief (
    release_id  BIGINT NOT NULL,
    track_slug  TEXT NOT NULL,
    slug        TEXT NOT NULL,
    title       TEXT NOT NULL,
    milestones  JSONB NOT NULL,
    rubric      JSONB NOT NULL DEFAULT '[]'::jsonb,
    PRIMARY KEY (release_id, track_slug, slug),
    FOREIGN KEY (release_id, track_slug) REFERENCES track (release_id, slug) ON DELETE CASCADE
);

CREATE TABLE company (
    release_id         BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    slug               TEXT NOT NULL,
    name               TEXT NOT NULL,
    type               TEXT NOT NULL CHECK (type IN ('service', 'product', 'gcc', 'startup')),
    rounds             JSONB NOT NULL DEFAULT '[]'::jsonb,
    topic_frequencies  JSONB NOT NULL DEFAULT '{}'::jsonb,
    source_count       INT NOT NULL DEFAULT 0,
    PRIMARY KEY (release_id, slug)
);

CREATE TABLE synonym (
    release_id       BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    term             TEXT NOT NULL,
    topic_slug       TEXT,
    competency_slug  TEXT,
    weight           NUMERIC(4, 2) NOT NULL DEFAULT 1.0,
    PRIMARY KEY (release_id, term),
    CHECK (topic_slug IS NOT NULL OR competency_slug IS NOT NULL)
);
