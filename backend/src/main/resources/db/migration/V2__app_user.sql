-- Spec 002: one row per person per OAuth provider.
-- A user is identified by (provider, provider_subject), never by email: emails change and the
-- same address can arrive from two providers, which must stay two separate users.
CREATE TABLE app_user (
    id               uuid        PRIMARY KEY,
    provider         text        NOT NULL,
    provider_subject text        NOT NULL,
    email            text,
    display_name     text,
    time_zone        text        NOT NULL DEFAULT 'UTC',
    created_at       timestamptz NOT NULL,
    last_login_at    timestamptz NOT NULL,
    CONSTRAINT app_user_provider_subject_key UNIQUE (provider, provider_subject)
);
