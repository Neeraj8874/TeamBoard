-- Phase 2: organizations (tenants), memberships, projects, tasks, comments,
-- and PostgreSQL Row-Level Security as the last line of tenant isolation.

-- ---------------------------------------------------------------------------
-- Session context read by the RLS policies. The application sets both values with
-- set_config(..., is_local => true) at the start of every transaction
-- (TenantAwareTransactionManager), so they never outlive the transaction.
-- An unset or empty value yields NULL, and NULL matches no row: fail closed.
-- ---------------------------------------------------------------------------
CREATE FUNCTION app_current_org_id() RETURNS uuid
    LANGUAGE sql STABLE PARALLEL SAFE
    AS $$ SELECT nullif(current_setting('app.current_org_id', true), '')::uuid $$;

CREATE FUNCTION app_current_user_id() RETURNS uuid
    LANGUAGE sql STABLE PARALLEL SAFE
    AS $$ SELECT nullif(current_setting('app.current_user_id', true), '')::uuid $$;

REVOKE ALL ON FUNCTION app_current_org_id(), app_current_user_id() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION app_current_org_id(), app_current_user_id() TO ${app_role};

-- ---------------------------------------------------------------------------
-- Tables
-- ---------------------------------------------------------------------------
CREATE TABLE organizations (
    id         uuid         PRIMARY KEY,
    name       varchar(100) NOT NULL,
    slug       varchar(64)  NOT NULL,
    owner_id   uuid         NOT NULL REFERENCES users (id),
    created_at timestamptz  NOT NULL,
    updated_at timestamptz  NOT NULL,
    CONSTRAINT organizations_slug_key UNIQUE (slug)
);

CREATE TABLE memberships (
    id        uuid        PRIMARY KEY,
    org_id    uuid        NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    user_id   uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role      varchar(16) NOT NULL,
    joined_at timestamptz NOT NULL,
    CONSTRAINT memberships_org_user_key UNIQUE (org_id, user_id),
    CONSTRAINT memberships_role_known CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER', 'VIEWER'))
);
CREATE INDEX memberships_user_idx ON memberships (user_id);
-- Exactly one OWNER per org (the role-management rules in Phase 3 rely on it).
CREATE UNIQUE INDEX memberships_one_owner_per_org ON memberships (org_id) WHERE role = 'OWNER';

CREATE TABLE projects (
    id          uuid          PRIMARY KEY,
    org_id      uuid          NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name        varchar(100)  NOT NULL,
    description varchar(2000) NOT NULL DEFAULT '',
    created_by  uuid          NOT NULL REFERENCES users (id),
    created_at  timestamptz   NOT NULL,
    updated_at  timestamptz   NOT NULL,
    archived_at timestamptz,
    -- Target of the composite foreign key from tasks: a task's project is in the task's org.
    CONSTRAINT projects_id_org_key UNIQUE (id, org_id)
);
CREATE INDEX projects_org_name_idx ON projects (org_id, name);

CREATE TABLE tasks (
    id          uuid           PRIMARY KEY,
    org_id      uuid           NOT NULL,
    project_id  uuid           NOT NULL,
    title       varchar(200)   NOT NULL,
    description varchar(10000) NOT NULL DEFAULT '',
    status      varchar(16)    NOT NULL,
    assignee_id uuid,
    due_date    date,
    created_by  uuid           NOT NULL REFERENCES users (id),
    created_at  timestamptz    NOT NULL,
    updated_at  timestamptz    NOT NULL,
    version     bigint         NOT NULL DEFAULT 0,
    CONSTRAINT tasks_id_org_key UNIQUE (id, org_id),
    CONSTRAINT tasks_status_known CHECK (status IN ('TODO', 'IN_PROGRESS', 'DONE')),
    -- The project must belong to the same org as the task.
    CONSTRAINT tasks_project_same_org FOREIGN KEY (project_id, org_id)
        REFERENCES projects (id, org_id) ON DELETE CASCADE,
    -- The assignee must be a member of the task's org; leaving the org unassigns.
    CONSTRAINT tasks_assignee_is_member FOREIGN KEY (org_id, assignee_id)
        REFERENCES memberships (org_id, user_id) ON DELETE SET NULL (assignee_id)
);
CREATE INDEX tasks_org_project_status_idx ON tasks (org_id, project_id, status);
CREATE INDEX tasks_org_assignee_idx ON tasks (org_id, assignee_id) WHERE assignee_id IS NOT NULL;

CREATE TABLE comments (
    id         uuid          PRIMARY KEY,
    org_id     uuid          NOT NULL,
    task_id    uuid          NOT NULL,
    author_id  uuid          NOT NULL REFERENCES users (id),
    body       varchar(5000) NOT NULL,
    created_at timestamptz   NOT NULL,
    -- The task must belong to the same org as the comment.
    CONSTRAINT comments_task_same_org FOREIGN KEY (task_id, org_id)
        REFERENCES tasks (id, org_id) ON DELETE CASCADE
);
CREATE INDEX comments_org_task_created_idx ON comments (org_id, task_id, created_at);

-- ---------------------------------------------------------------------------
-- Row-Level Security. The runtime role owns no table and has NOBYPASSRLS (ADR-0003),
-- so these policies always apply to it. Flyway (the owner) is not subject to them.
-- ---------------------------------------------------------------------------
ALTER TABLE organizations ENABLE ROW LEVEL SECURITY;
ALTER TABLE memberships   ENABLE ROW LEVEL SECURITY;
ALTER TABLE projects      ENABLE ROW LEVEL SECURITY;
ALTER TABLE tasks         ENABLE ROW LEVEL SECURITY;
ALTER TABLE comments      ENABLE ROW LEVEL SECURITY;

-- An org is visible inside its own tenant context, and to its members (the org switcher).
-- It can only be written inside its own tenant context.
CREATE POLICY organizations_tenant ON organizations
    USING (id = app_current_org_id()
           OR EXISTS (SELECT 1 FROM memberships m
                      WHERE m.org_id = organizations.id AND m.user_id = app_current_user_id()))
    WITH CHECK (id = app_current_org_id());

-- A user sees their own memberships everywhere (needed to authorize a request before a
-- tenant is bound) and every membership of the current tenant. Writes only in the tenant.
CREATE POLICY memberships_tenant ON memberships
    USING (org_id = app_current_org_id() OR user_id = app_current_user_id())
    WITH CHECK (org_id = app_current_org_id());

CREATE POLICY projects_tenant ON projects
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());
CREATE POLICY tasks_tenant ON tasks
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());
CREATE POLICY comments_tenant ON comments
    USING (org_id = app_current_org_id()) WITH CHECK (org_id = app_current_org_id());

-- ---------------------------------------------------------------------------
-- Least-privilege grants. Org deletion (Phase 4) and membership changes (Phase 3)
-- get their DELETE/UPDATE grants with the migrations that introduce them.
-- ---------------------------------------------------------------------------
GRANT SELECT, INSERT, UPDATE ON organizations TO ${app_role};
GRANT SELECT, INSERT ON memberships TO ${app_role};
GRANT SELECT, INSERT, UPDATE, DELETE ON projects, tasks, comments TO ${app_role};
