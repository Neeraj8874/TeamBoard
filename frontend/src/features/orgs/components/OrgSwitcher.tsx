import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { orgApi, orgKeys } from '../api';

/** Lists the caller's orgs; picking one opens its projects. */
export function OrgSwitcher({ currentOrgId }: { currentOrgId: string | undefined }) {
  const navigate = useNavigate();
  const { data } = useQuery({ queryKey: orgKeys.mine, queryFn: orgApi.listMine });
  const orgs = data?.content ?? [];
  return (
    <label className="flex items-center gap-2 text-sm">
      <span className="sr-only">Organization</span>
      <select
        value={currentOrgId ?? ''}
        onChange={(event) =>
          void navigate(event.target.value ? `/orgs/${event.target.value}` : '/')
        }
        className="rounded-md border border-slate-300 bg-white px-2 py-1"
      >
        <option value="">All organizations</option>
        {orgs.map((org) => (
          <option key={org.id} value={org.id}>
            {org.name} ({org.role.toLowerCase()})
          </option>
        ))}
      </select>
    </label>
  );
}
