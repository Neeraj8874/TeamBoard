-- Phase 3: invitations, role changes, member removal and ownership transfer.

-- ---------------------------------------------------------------------------
-- Invitations. Only the SHA-256 hash of the emailed token is stored. An invitation
-- is single use (accepted_at), revocable (revoked_at) and expires (expires_at).
-- OWNER is never invitable: ownership changes hands only through a transfer.
-- ---------------------------------------------------------------------------
CREATE TABLE invitations (
    id          uuid         PRIMARY KEY,
    org_id      uuid         NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    email       varchar(254) NOT NULL,
    role        varchar(16)  NOT NULL,
    token_hash  varchar(64)  NOT NULL,
    invited_by  uuid         NOT NULL REFERENCES users (id),
    created_at  timestamptz  NOT NULL,
    expires_at  timestamptz  NOT NULL,
    accepted_at timestamptz,
    accepted_by uuid         REFERENCES users (id),
    revoked_at  timestamptz,
    CONSTRAINT invitations_token_hash_key UNIQUE (token_hash),
    CONSTRAINT invitations_hash_is_sha256_hex CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT invitations_role_invitable CHECK (role IN ('ADMIN', 'MEMBER', 'VIEWER')),
    CONSTRAINT invitations_email_normalised CHECK (email = lower(email)),
    CONSTRAINT invitations_acceptance_complete CHECK ((accepted_at IS NULL) = (accepted_by IS NULL)),
    CONSTRAINT invitations_single_outcome CHECK (accepted_at IS NULL OR revoked_at IS NULL),
    CONSTRAINT invitations_expiry_after_creation CHECK (expires_at > created_at)
);
-- At most one outstanding invitation per address and org; a re-invite revokes the old one.
CREATE UNIQUE INDEX invitations_one_outstanding_per_email
    ON invitations (org_id, email) WHERE accepted_at IS NULL AND revoked_at IS NULL;
CREATE INDEX invitations_org_created_idx ON invitations (org_id, created_at DESC);

ALTER TABLE invitations ENABLE ROW LEVEL SECURITY;
CREATE POLICY invitations_tenant ON invitations
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());

-- ---------------------------------------------------------------------------
-- The invitee is not a member yet, so RLS hides the invitation from them. This
-- function answers exactly one question for the holder of a token: which org issued
-- this usable invitation? It returns nothing else, and only for the full 256-bit
-- token hash. The application then binds that org as the tenant and loads the
-- invitation under RLS like any other tenant row.
-- SECURITY DEFINER runs as the schema owner (not subject to RLS); search_path is
-- pinned so a caller cannot substitute objects.
-- ---------------------------------------------------------------------------
CREATE FUNCTION invitation_org_id(p_token_hash varchar) RETURNS uuid
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path = pg_catalog, pg_temp
    AS $$
        SELECT i.org_id FROM public.invitations i
        WHERE i.token_hash = p_token_hash
          AND i.accepted_at IS NULL
          AND i.revoked_at IS NULL
          AND i.expires_at > now()
    $$;
REVOKE ALL ON FUNCTION invitation_org_id(varchar) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION invitation_org_id(varchar) TO ${app_role};

-- ---------------------------------------------------------------------------
-- Memberships become mutable (role changes, removal). Replace the single policy
-- with one per command: a user's own memberships in OTHER orgs stay readable (to
-- authorize a request before its tenant is bound) but are never writable from
-- another tenant's context.
-- ---------------------------------------------------------------------------
DROP POLICY memberships_tenant ON memberships;
CREATE POLICY memberships_select ON memberships FOR SELECT
    USING (org_id = app_current_org_id() OR user_id = app_current_user_id());
CREATE POLICY memberships_insert ON memberships FOR INSERT
    WITH CHECK (org_id = app_current_org_id());
CREATE POLICY memberships_update ON memberships FOR UPDATE
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());
CREATE POLICY memberships_delete ON memberships FOR DELETE
    USING (org_id = app_current_org_id());

-- ---------------------------------------------------------------------------
-- Least-privilege grants: only the role column of a membership can change.
-- ---------------------------------------------------------------------------
GRANT UPDATE (role), DELETE ON memberships TO ${app_role};
GRANT SELECT, INSERT, UPDATE ON invitations TO ${app_role};
