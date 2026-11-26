-- Phase 1: accounts, refresh tokens (sessions) and emailed single-use tokens.
-- Not tenant-owned (no org_id): users exist independently of organisations.

CREATE TABLE users (
    id                 uuid         PRIMARY KEY,
    email              varchar(254) NOT NULL,
    password_hash      varchar(255),
    name               varchar(100) NOT NULL,
    email_verified_at  timestamptz,
    failed_login_count integer      NOT NULL DEFAULT 0,
    locked_until       timestamptz,
    created_at         timestamptz  NOT NULL,
    updated_at         timestamptz  NOT NULL,
    deleted_at         timestamptz,
    version            bigint       NOT NULL DEFAULT 0,
    CONSTRAINT users_email_lower_case CHECK (email = lower(email)),
    CONSTRAINT users_failed_login_count_non_negative CHECK (failed_login_count >= 0)
);

-- One live account per address; a soft-deleted account frees its address.
CREATE UNIQUE INDEX users_email_active_key ON users (email) WHERE deleted_at IS NULL;

CREATE TABLE refresh_tokens (
    id                 uuid        PRIMARY KEY,
    user_id            uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id          uuid        NOT NULL,
    token_hash         varchar(64) NOT NULL,
    ip_address         varchar(45) NOT NULL,
    user_agent         varchar(255) NOT NULL,
    created_at         timestamptz NOT NULL,
    session_started_at timestamptz NOT NULL,
    last_used_at       timestamptz,
    expires_at         timestamptz NOT NULL,
    revoked_at         timestamptz,
    replaced_by        uuid        REFERENCES refresh_tokens (id) ON DELETE SET NULL,
    CONSTRAINT refresh_tokens_token_hash_key UNIQUE (token_hash),
    CONSTRAINT refresh_tokens_hash_is_sha256_hex CHECK (token_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX refresh_tokens_family_idx ON refresh_tokens (family_id);
CREATE INDEX refresh_tokens_user_active_idx ON refresh_tokens (user_id) WHERE revoked_at IS NULL;
CREATE INDEX refresh_tokens_expires_at_idx ON refresh_tokens (expires_at);

CREATE TABLE verification_tokens (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       varchar(32) NOT NULL,
    token_hash varchar(64) NOT NULL,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    CONSTRAINT verification_tokens_token_hash_key UNIQUE (token_hash),
    CONSTRAINT verification_tokens_hash_is_sha256_hex CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT verification_tokens_type_known CHECK (type IN ('EMAIL_VERIFY', 'PASSWORD_RESET'))
);

CREATE INDEX verification_tokens_outstanding_idx
    ON verification_tokens (user_id, type) WHERE used_at IS NULL;
CREATE INDEX verification_tokens_expires_at_idx ON verification_tokens (expires_at);

-- Least privilege for the runtime role. Users are soft-deleted, so no DELETE.
-- Tokens are deleted by the expiry purge job.
GRANT SELECT, INSERT, UPDATE ON users TO ${app_role};
GRANT SELECT, INSERT, UPDATE, DELETE ON refresh_tokens TO ${app_role};
GRANT SELECT, INSERT, UPDATE, DELETE ON verification_tokens TO ${app_role};
