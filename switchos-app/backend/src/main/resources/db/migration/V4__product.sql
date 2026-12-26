ALTER TABLE skill_report ADD COLUMN shared BOOLEAN NOT NULL DEFAULT false;

ALTER TABLE onboarding ADD COLUMN schedule JSONB NOT NULL DEFAULT '{}'::jsonb;

CREATE TABLE waitlist (
    id          BIGSERIAL PRIMARY KEY,
    email       TEXT NOT NULL CHECK (email = lower(email)),
    track_slug  TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (email, track_slug)
);

CREATE TABLE referral_link (
    user_id  UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    code     TEXT NOT NULL UNIQUE
);

CREATE UNIQUE INDEX referral_invitee_once ON referral (invitee_id) WHERE invitee_id IS NOT NULL;

CREATE TABLE sprint (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    company_slug  TEXT NOT NULL,
    days          SMALLINT NOT NULL CHECK (days IN (3, 7, 14)),
    start_date    DATE NOT NULL,
    ended_at      TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX sprint_one_active ON sprint (user_id) WHERE ended_at IS NULL;

ALTER TABLE scheduled_task ADD COLUMN sprint_id UUID REFERENCES sprint (id) ON DELETE CASCADE;
ALTER TABLE scheduled_task ADD COLUMN topic_title TEXT NOT NULL DEFAULT '';

ALTER TABLE user_resource ADD COLUMN applied_version_id UUID REFERENCES plan_version (id) ON DELETE SET NULL;

CREATE TABLE reminder_log (
    user_id  UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    sent_on  DATE NOT NULL,
    PRIMARY KEY (user_id, sent_on)
);

ALTER TABLE plan_version ADD COLUMN parent_id UUID REFERENCES plan_version (id) ON DELETE SET NULL;
