-- Phase 5: platform super-admins, org-scoped API keys and the append-only audit log.

-- ---------------------------------------------------------------------------
-- Super-admin flag. The runtime role may read it but never write it: INSERT and
-- UPDATE on users are narrowed to an explicit column list that leaves it out, so
-- no application bug (or mass-assignment) can make anyone a super-admin. Granting
-- the flag is a deliberate DBA action (docs/DEPLOYMENT.md).
-- ---------------------------------------------------------------------------
ALTER TABLE users ADD COLUMN is_super_admin boolean NOT NULL DEFAULT false;

REVOKE INSERT, UPDATE ON users FROM ${app_role};
GRANT INSERT (id, email, password_hash, name, email_verified_at, failed_login_count, locked_until,
              created_at, updated_at, deleted_at, version, mfa_enabled, mfa_secret,
              mfa_last_used_step)
    ON users TO ${app_role};
GRANT UPDATE (email, password_hash, name, email_verified_at, failed_login_count, locked_until,
              updated_at, deleted_at, version, mfa_enabled, mfa_secret, mfa_last_used_step)
    ON users TO ${app_role};

-- ---------------------------------------------------------------------------
-- API keys: tb_live_<prefix>_<secret>. Only the SHA-256 of the whole key is
-- stored; the prefix is the lookup handle and is not secret.
-- ---------------------------------------------------------------------------
CREATE TABLE api_keys (
    id           uuid         PRIMARY KEY,
    org_id       uuid         NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name         varchar(100) NOT NULL,
    prefix       varchar(16)  NOT NULL,
    key_hash     varchar(64)  NOT NULL,
    scopes       text[]       NOT NULL,
    created_by   uuid         NOT NULL REFERENCES users (id),
    created_at   timestamptz  NOT NULL,
    last_used_at timestamptz,
    expires_at   timestamptz,
    revoked_at   timestamptz,
    CONSTRAINT api_keys_prefix_key UNIQUE (prefix),
    CONSTRAINT api_keys_prefix_format CHECK (prefix ~ '^[a-z2-7]{12}$'),
    CONSTRAINT api_keys_hash_is_sha256_hex CHECK (key_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT api_keys_has_scopes CHECK (cardinality(scopes) > 0),
    CONSTRAINT api_keys_expiry_after_creation CHECK (expires_at IS NULL OR expires_at > created_at)
);

CREATE INDEX api_keys_org_created_idx ON api_keys (org_id, created_at DESC);

ALTER TABLE api_keys ENABLE ROW LEVEL SECURITY;
CREATE POLICY api_keys_tenant ON api_keys
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());

-- An API-key request arrives with no tenant bound, and RLS hides every key. This
-- function answers one question: which org does the usable key with this exact
-- prefix belong to? The key is then loaded and its hash compared under RLS, in that
-- org's context (same pattern as invitation_org_id, ADR-0016).
CREATE FUNCTION api_key_org_id(p_prefix varchar) RETURNS uuid
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path = pg_catalog, pg_temp
    AS $$
        SELECT k.org_id FROM public.api_keys k
        WHERE k.prefix = p_prefix
          AND k.revoked_at IS NULL
          AND (k.expires_at IS NULL OR k.expires_at > now())
    $$;
REVOKE ALL ON FUNCTION api_key_org_id(varchar) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION api_key_org_id(varchar) TO ${app_role};

-- Keys are immutable apart from usage tracking and revocation; never deleted by the
-- app (they disappear with their org).
GRANT SELECT, INSERT ON api_keys TO ${app_role};
GRANT UPDATE (last_used_at, revoked_at) ON api_keys TO ${app_role};

-- ---------------------------------------------------------------------------
-- Audit log. Append-only twice over: the runtime role has no UPDATE or DELETE
-- grant, and a trigger rejects UPDATE, DELETE and TRUNCATE for every role
-- (including the owner, short of dropping the trigger in a migration).
-- org_id has no foreign key on purpose: the record of a deleted org must survive it.
-- ---------------------------------------------------------------------------
CREATE TABLE audit_log (
    id               uuid         PRIMARY KEY,
    org_id           uuid,
    actor_user_id    uuid,
    actor_api_key_id uuid,
    impersonator_id  uuid,
    action           varchar(64)  NOT NULL,
    resource_type    varchar(64),
    resource_id      varchar(64),
    metadata         jsonb        NOT NULL DEFAULT '{}'::jsonb,
    ip               varchar(45),
    user_agent       varchar(255),
    created_at       timestamptz  NOT NULL,
    CONSTRAINT audit_log_action_format CHECK (action ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT audit_log_metadata_is_object CHECK (jsonb_typeof(metadata) = 'object')
);

CREATE INDEX audit_log_org_created_idx ON audit_log (org_id, created_at DESC);
CREATE INDEX audit_log_platform_created_idx ON audit_log (created_at DESC) WHERE org_id IS NULL;
CREATE INDEX audit_log_actor_created_idx ON audit_log (actor_user_id, created_at DESC);

-- A tenant transaction sees and writes only its own org's entries; a transaction
-- with no tenant bound sees and writes only platform entries (org_id IS NULL).
ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
CREATE POLICY audit_log_select ON audit_log FOR SELECT
    USING (org_id IS NOT DISTINCT FROM app_current_org_id());
CREATE POLICY audit_log_insert ON audit_log FOR INSERT
    WITH CHECK (org_id IS NOT DISTINCT FROM app_current_org_id());

CREATE FUNCTION audit_log_reject_change() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
    AS $$
    BEGIN
        RAISE EXCEPTION 'audit_log is append-only' USING ERRCODE = 'insufficient_privilege';
    END
    $$;
REVOKE ALL ON FUNCTION audit_log_reject_change() FROM PUBLIC;

CREATE TRIGGER audit_log_append_only_rows BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_reject_change();
CREATE TRIGGER audit_log_append_only_truncate BEFORE TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION audit_log_reject_change();

GRANT SELECT, INSERT ON audit_log TO ${app_role};
