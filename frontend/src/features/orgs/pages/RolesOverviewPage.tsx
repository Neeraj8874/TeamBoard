import { useOrgId, usePermissions } from '@/shared/auth/permissions';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';

/**
 * What each role may do, in words (the authoritative matrix is `RolePermissions` on the server and
 * docs/AUTHORIZATION.md), plus the caller's actual permissions as the server reports them.
 */
const ROLES = [
  {
    role: 'OWNER',
    summary:
      'Everything, including deleting the organization and transferring ownership. Exactly one per organization.',
  },
  {
    role: 'ADMIN',
    summary:
      'Everything except deleting the organization and transferring ownership; can invite, promote and remove only members and viewers.',
  },
  {
    role: 'MEMBER',
    summary: 'Reads everything; creates tasks and comments; edits and deletes only their own.',
  },
  { role: 'VIEWER', summary: 'Read-only.' },
] as const;

export function RolesOverviewPage() {
  const { data, isPending } = usePermissions(useOrgId());
  return (
    <>
      <PageHeader title="Roles" />
      <div className="grid gap-6 md:grid-cols-2">
        <Card title="Roles in an organization">
          <dl className="flex flex-col gap-3 text-sm">
            {ROLES.map(({ role, summary }) => (
              <div key={role}>
                <dt className="font-semibold">{role}</dt>
                <dd className="text-slate-600">{summary}</dd>
              </div>
            ))}
          </dl>
        </Card>
        <Card title="Your permissions here">
          {isPending ? <Spinner /> : null}
          {data ? (
            <>
              <p className="mb-2 text-sm">
                Your role: <strong>{data.role}</strong>
              </p>
              <ul className="flex flex-wrap gap-2">
                {data.permissions.map((code) => (
                  <li key={code} className="rounded bg-slate-100 px-2 py-1 font-mono text-xs">
                    {code}
                  </li>
                ))}
              </ul>
            </>
          ) : null}
        </Card>
      </div>
    </>
  );
}
