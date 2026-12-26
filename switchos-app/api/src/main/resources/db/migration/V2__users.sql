CREATE TABLE app_user (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email          TEXT NOT NULL,
    name           TEXT,
    auth_provider  TEXT NOT NULL CHECK (auth_provider IN ('email', 'google')),
    google_sub     TEXT UNIQUE,
    role           TEXT NOT NULL DEFAULT 'user' CHECK (role IN ('user', 'admin')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at     TIMESTAMPTZ,
    CHECK (email = lower(email))
);
CREATE UNIQUE INDEX app_user_email_live ON app_user (email) WHERE deleted_at IS NULL;

CREATE TABLE email_code (
    id           BIGSERIAL PRIMARY KEY,
    email        TEXT NOT NULL,
    code_hash    TEXT NOT NULL,
    attempts     SMALLINT NOT NULL DEFAULT 0,
    expires_at   TIMESTAMPTZ NOT NULL,
    consumed_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX email_code_email_created ON email_code (email, created_at DESC);

CREATE TABLE onboarding (
    user_id        UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    target_track   TEXT NOT NULL,
    weekly_hours   NUMERIC(4, 1) NOT NULL CHECK (weekly_hours > 0),
    deadline       DATE,
    answers        JSONB NOT NULL,
    jd_text        TEXT,
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE skill_report (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    track_slug  TEXT NOT NULL,
    release_id  BIGINT NOT NULL REFERENCES content_release (id),
    report      JSONB NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX skill_report_user ON skill_report (user_id, created_at DESC);

CREATE TABLE plan (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    track_slug         TEXT NOT NULL,
    active_version_id  UUID,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, track_slug)
);

CREATE TABLE plan_version (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plan_id      UUID NOT NULL REFERENCES plan (id) ON DELETE CASCADE,
    version_no   INT NOT NULL,
    release_id   BIGINT NOT NULL REFERENCES content_release (id),
    inputs_hash  TEXT NOT NULL,
    topics       JSONB NOT NULL,
    cut_index    INT NOT NULL,
    created_by   TEXT NOT NULL CHECK (created_by IN ('onboarding', 'replan', 'add_resource', 'user')),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (plan_id, version_no)
);
ALTER TABLE plan ADD CONSTRAINT plan_active_version_fk FOREIGN KEY (active_version_id) REFERENCES plan_version (id) DEFERRABLE INITIALLY DEFERRED;

CREATE TABLE scheduled_task (
    id               BIGSERIAL PRIMARY KEY,
    plan_version_id  UUID NOT NULL REFERENCES plan_version (id) ON DELETE CASCADE,
    user_id          UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    task_date        DATE NOT NULL,
    window_label     TEXT NOT NULL,
    slot             TEXT NOT NULL CHECK (slot IN ('learn', 'practice', 'revise', 'check')),
    topic_slug       TEXT NOT NULL,
    resource_id      TEXT,
    minutes          INT NOT NULL CHECK (minutes > 0),
    xp               INT NOT NULL DEFAULT 0,
    status           TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'done', 'skipped', 'moved')),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX scheduled_task_user_date ON scheduled_task (user_id, task_date);

CREATE TABLE checkpoint_attempt (
    id            BIGSERIAL PRIMARY KEY,
    user_id       UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    release_id    BIGINT NOT NULL REFERENCES content_release (id),
    topic_slug    TEXT NOT NULL,
    score         SMALLINT NOT NULL CHECK (score BETWEEN 0 AND 5),
    answers       JSONB NOT NULL,
    attempted_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX checkpoint_attempt_user ON checkpoint_attempt (user_id, topic_slug);

CREATE TABLE user_resource (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    title       TEXT NOT NULL,
    url         TEXT NOT NULL,
    sections    JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE progress_link (
    user_id   UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    platform  TEXT NOT NULL CHECK (platform IN ('codeforces', 'github', 'leetcode')),
    handle    TEXT NOT NULL,
    PRIMARY KEY (user_id, platform)
);

CREATE TABLE streak (
    user_id           UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    current_days      INT NOT NULL DEFAULT 0,
    longest_days      INT NOT NULL DEFAULT 0,
    freezes_left      INT NOT NULL DEFAULT 0,
    last_active_date  DATE
);

CREATE TABLE xp_event (
    id          BIGSERIAL PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    source      TEXT NOT NULL,
    amount      INT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX xp_event_user ON xp_event (user_id, created_at DESC);

CREATE TABLE user_badge (
    user_id    UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    badge      TEXT NOT NULL,
    earned_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, badge)
);

CREATE TABLE circle (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name         TEXT NOT NULL,
    invite_code  TEXT NOT NULL UNIQUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE circle_member (
    circle_id  UUID NOT NULL REFERENCES circle (id) ON DELETE CASCADE,
    user_id    UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    joined_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (circle_id, user_id)
);

CREATE TABLE referral (
    id                 BIGSERIAL PRIMARY KEY,
    referrer_id        UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    invitee_id         UUID REFERENCES app_user (id) ON DELETE SET NULL,
    code               TEXT NOT NULL,
    status             TEXT NOT NULL DEFAULT 'sent' CHECK (status IN ('sent', 'signed_up', 'subscribed', 'rewarded')),
    reward_granted_at  TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX referral_code ON referral (code);

CREATE TABLE interview_report (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id            UUID REFERENCES app_user (id) ON DELETE SET NULL,
    company_slug       TEXT NOT NULL,
    role               TEXT NOT NULL,
    interview_date     DATE,
    rounds             JSONB NOT NULL DEFAULT '[]'::jsonb,
    topic_tags         TEXT[] NOT NULL DEFAULT '{}',
    consent            BOOLEAN NOT NULL,
    nda_confirmed      BOOLEAN NOT NULL,
    moderation_status  TEXT NOT NULL DEFAULT 'pending' CHECK (moderation_status IN ('pending', 'approved', 'rejected')),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (consent AND nda_confirmed)
);

CREATE TABLE offer_story (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    company_type   TEXT NOT NULL CHECK (company_type IN ('service', 'product', 'gcc', 'startup')),
    consent_level  TEXT NOT NULL CHECK (consent_level IN ('private', 'anonymous', 'first_name', 'full_name')),
    body           TEXT NOT NULL,
    approved       BOOLEAN NOT NULL DEFAULT false,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE subscription (
    id                         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                    UUID NOT NULL UNIQUE REFERENCES app_user (id) ON DELETE CASCADE,
    razorpay_subscription_id   TEXT UNIQUE,
    plan_code                  TEXT NOT NULL DEFAULT 'trial',
    status                     TEXT NOT NULL CHECK (status IN ('trialing', 'active', 'past_due', 'cancelled', 'expired')),
    trial_ends_at              TIMESTAMPTZ,
    current_period_end         TIMESTAMPTZ,
    founding_price_lock_until  TIMESTAMPTZ,
    updated_at                 TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE payment_event (
    id               BIGSERIAL PRIMARY KEY,
    event_id         TEXT NOT NULL UNIQUE,
    event_type       TEXT NOT NULL,
    signature_valid  BOOLEAN NOT NULL,
    payload          JSONB NOT NULL,
    received_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at     TIMESTAMPTZ
);

CREATE TABLE notification_pref (
    user_id        UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    channel        TEXT NOT NULL CHECK (channel IN ('email', 'push')),
    reminder_time  TIME,
    quiet_start    TIME,
    quiet_end      TIME,
    enabled        BOOLEAN NOT NULL DEFAULT true,
    PRIMARY KEY (user_id, channel)
);
