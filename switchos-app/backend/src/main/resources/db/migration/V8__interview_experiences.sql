CREATE TABLE linked_experience (
    release_id         BIGINT NOT NULL REFERENCES content_release (id) ON DELETE CASCADE,
    id                 TEXT NOT NULL,
    company            TEXT NOT NULL,
    role               TEXT NOT NULL,
    track_slug         TEXT,
    interviewed_month  DATE NOT NULL,
    date_basis         TEXT NOT NULL CHECK (date_basis IN ('interviewed', 'posted')),
    outcome            TEXT NOT NULL CHECK (outcome IN ('offer', 'rejected', 'pending', 'unknown')),
    experience_years   INT,
    rounds             JSONB NOT NULL DEFAULT '[]'::jsonb,
    topics             JSONB NOT NULL DEFAULT '[]'::jsonb,
    summary            TEXT NOT NULL,
    source             TEXT NOT NULL,
    url                TEXT NOT NULL,
    PRIMARY KEY (release_id, id)
);

CREATE TABLE interview_experience (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    company            TEXT NOT NULL CHECK (char_length(company) BETWEEN 1 AND 64),
    role               TEXT NOT NULL CHECK (char_length(role) BETWEEN 1 AND 80),
    track_slug         TEXT,
    interviewed_month  DATE NOT NULL,
    outcome            TEXT NOT NULL CHECK (outcome IN ('offer', 'rejected', 'pending', 'unknown')),
    experience_years   INT CHECK (experience_years BETWEEN 0 AND 40),
    rounds             JSONB NOT NULL DEFAULT '[]'::jsonb,
    topics             JSONB NOT NULL DEFAULT '[]'::jsonb,
    questions          JSONB NOT NULL DEFAULT '[]'::jsonb,
    tips               TEXT CHECK (char_length(tips) <= 4000),
    anonymous          BOOLEAN NOT NULL DEFAULT true,
    hidden             BOOLEAN NOT NULL DEFAULT false,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX interview_experience_company ON interview_experience (lower(company), interviewed_month DESC);
CREATE INDEX interview_experience_user ON interview_experience (user_id);
