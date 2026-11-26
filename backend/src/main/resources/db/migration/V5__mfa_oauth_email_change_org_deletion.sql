-- Phase 4: TOTP MFA, OAuth accounts, email change and organization deletion.

-- ---------------------------------------------------------------------------
-- TOTP MFA on the user. mfa_secret is AES-256-GCM ciphertext written by a JPA
-- AttributeConverter ("v1:" + base64(iv || ciphertext || tag)); the key never
-- reaches the database. mfa_last_used_step is the RFC 6238 time step of the last
-- accepted code: a code for that step or an earlier one is never accepted again.
-- A secret without mfa_enabled is an enrollment that has not been confirmed yet.
-- ---------------------------------------------------------------------------
ALTER TABLE users
    ADD COLUMN mfa_enabled        boolean      NOT NULL DEFAULT false,
    ADD COLUMN mfa_secret         varchar(255),
    ADD COLUMN mfa_last_used_step bigint,
    ADD CONSTRAINT users_mfa_enabled_has_secret CHECK (NOT mfa_enabled OR mfa_secret IS NOT NULL),
    ADD CONSTRAINT users_mfa_secret_encrypted CHECK (mfa_secret IS NULL OR mfa_secret LIKE 'v1:%');

-- One-time backup codes: 80 random bits each, so a plain SHA-256 is enough (as for tokens).
CREATE TABLE mfa_backup_codes (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash  varchar(64) NOT NULL,
    created_at timestamptz NOT NULL,
    used_at    timestamptz,
    CONSTRAINT mfa_backup_codes_hash_is_sha256_hex CHECK (code_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT mfa_backup_codes_user_hash_key UNIQUE (user_id, code_hash)
);

-- ---------------------------------------------------------------------------
-- External identities. A provider account belongs to at most one user, and a user
-- links at most one account per provider. email is the provider's verified address
-- when the link was made (shown on the account page; never used to sign in).
-- ---------------------------------------------------------------------------
CREATE TABLE oauth_accounts (
    id               uuid         PRIMARY KEY,
    user_id          uuid         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider         varchar(32)  NOT NULL,
    provider_user_id varchar(255) NOT NULL,
    email            varchar(254) NOT NULL,
    linked_at        timestamptz  NOT NULL,
    CONSTRAINT oauth_accounts_provider_subject_key UNIQUE (provider, provider_user_id),
    CONSTRAINT oauth_accounts_one_per_provider_key UNIQUE (user_id, provider),
    CONSTRAINT oauth_accounts_provider_format CHECK (provider ~ '^[a-z][a-z0-9-]{1,31}$'),
    CONSTRAINT oauth_accounts_email_lower_case CHECK (email = lower(email))
);

-- ---------------------------------------------------------------------------
-- Email change: the link goes to the NEW address, so the token carries it.
-- ---------------------------------------------------------------------------
ALTER TABLE verification_tokens
    ADD COLUMN new_email varchar(254),
    DROP CONSTRAINT verification_tokens_type_known,
    ADD CONSTRAINT verification_tokens_type_known
        CHECK (type IN ('EMAIL_VERIFY', 'PASSWORD_RESET', 'EMAIL_CHANGE')),
    ADD CONSTRAINT verification_tokens_new_email_iff_email_change
        CHECK ((type = 'EMAIL_CHANGE') = (new_email IS NOT NULL)),
    ADD CONSTRAINT verification_tokens_new_email_lower_case CHECK (new_email = lower(new_email));

-- ---------------------------------------------------------------------------
-- Organizations become deletable. As for memberships in V4, the single policy is
-- split per command: members still SEE their orgs from any context (org switcher),
-- but an org is only ever updated or deleted inside its own tenant context.
-- Deleting an org cascades to its memberships, invitations, projects, tasks and
-- comments (foreign keys ON DELETE CASCADE).
-- ---------------------------------------------------------------------------
DROP POLICY organizations_tenant ON organizations;
CREATE POLICY organizations_select ON organizations FOR SELECT
    USING (id = app_current_org_id()
           OR EXISTS (SELECT 1 FROM memberships m
                      WHERE m.org_id = organizations.id AND m.user_id = app_current_user_id()));
CREATE POLICY organizations_insert ON organizations FOR INSERT
    WITH CHECK (id = app_current_org_id());
CREATE POLICY organizations_update ON organizations FOR UPDATE
    USING (id = app_current_org_id()) WITH CHECK (id = app_current_org_id());
CREATE POLICY organizations_delete ON organizations FOR DELETE
    USING (id = app_current_org_id());

-- ---------------------------------------------------------------------------
-- Least-privilege grants. OAuth links are never updated, only added and removed.
-- ---------------------------------------------------------------------------
GRANT DELETE ON organizations TO ${app_role};
GRANT SELECT, INSERT, UPDATE, DELETE ON mfa_backup_codes TO ${app_role};
GRANT SELECT, INSERT, DELETE ON oauth_accounts TO ${app_role};
