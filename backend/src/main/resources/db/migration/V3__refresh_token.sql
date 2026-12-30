-- Spec 003: refresh tokens. Only the SHA-256 hash of each token is stored, never the token.
-- A family is one login: every rotation adds a row to the same family and revokes the
-- previous one. Presenting a token that was already rotated revokes the whole family.
CREATE TABLE refresh_token (
    id          uuid        PRIMARY KEY,
    user_id     uuid        NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    family_id   uuid        NOT NULL,
    token_hash  bytea       NOT NULL,
    expires_at  timestamptz NOT NULL,
    revoked_at  timestamptz,
    created_at  timestamptz NOT NULL,
    CONSTRAINT refresh_token_token_hash_key UNIQUE (token_hash)
);

CREATE INDEX refresh_token_family_id_idx ON refresh_token (family_id);
CREATE INDEX refresh_token_user_id_idx ON refresh_token (user_id);
