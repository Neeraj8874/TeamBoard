import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { messageOf } from '@/shared/api/problem';
import type { Page } from '@/shared/api/types';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { Spinner } from '@/shared/components/Layout';
import { Pagination } from '@/shared/components/Pagination';
import { Table } from '@/shared/components/Table';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import type { AuditEntry, AuditFilters } from '../api';

interface AuditLogProps {
  queryKey: readonly unknown[];
  load: (filters: AuditFilters, page: number) => Promise<Page<AuditEntry>>;
  /** Show the org filter (platform view). */
  withOrgFilter?: boolean;
}

const toIso = (local: string) => (local ? new Date(local).toISOString() : undefined);

/** A filterable, read-only audit log (there is no edit API). */
export function AuditLog({ queryKey, load, withOrgFilter = false }: AuditLogProps) {
  const [draft, setDraft] = useState<AuditFilters>({});
  const [filters, setFilters] = useState<AuditFilters>({});
  const [page, setPage] = useState(0);
  const { data, isPending, error } = useQuery({
    queryKey: [...queryKey, filters, page],
    queryFn: () => load(filters, page),
  });

  const apply = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setFilters({
      ...draft,
      action: draft.action?.trim().toUpperCase() ? draft.action.trim().toUpperCase() : undefined,
      from: toIso(draft.from ?? ''),
      to: toIso(draft.to ?? ''),
    });
  };
  const field = (key: keyof AuditFilters) => ({
    value: draft[key] ?? '',
    onChange: (event: { target: { value: string } }) =>
      setDraft((current) => ({ ...current, [key]: event.target.value })),
  });

  return (
    <div className="flex flex-col gap-4">
      <form
        onSubmit={apply}
        className="flex flex-wrap items-end gap-3"
        aria-label="Filter the audit log"
      >
        <TextField label="Action" placeholder="e.g. MEMBER_ROLE_CHANGED" {...field('action')} />
        <TextField label="Actor user id" {...field('actorUserId')} />
        <TextField label="Resource type" placeholder="e.g. task" {...field('resourceType')} />
        {withOrgFilter ? <TextField label="Org id" {...field('orgId')} /> : null}
        <TextField label="From" type="datetime-local" {...field('from')} />
        <TextField label="To" type="datetime-local" {...field('to')} />
        <Button type="submit">Apply</Button>
      </form>
      {error ? <Alert tone="error">{messageOf(error)}</Alert> : null}
      {isPending ? <Spinner /> : null}
      <Table
        caption="Audit log"
        rows={data?.content ?? []}
        rowKey={(entry) => entry.id}
        empty="No entries match."
        columns={[
          { header: 'When', cell: (entry) => formatDateTime(entry.createdAt) },
          {
            header: 'Action',
            cell: (entry) => <span className="font-mono text-xs">{entry.action}</span>,
          },
          {
            header: 'Actor',
            cell: (entry) => (
              <span className="font-mono text-xs">
                {entry.actorUserId ?? '—'}
                {entry.actorApiKeyId ? ` (API key ${entry.actorApiKeyId})` : ''}
                {entry.impersonatorId ? ` (impersonated by ${entry.impersonatorId})` : ''}
              </span>
            ),
          },
          {
            header: 'Target',
            cell: (entry) =>
              entry.resourceType ? `${entry.resourceType} ${entry.resourceId ?? ''}` : '—',
          },
          {
            header: 'Details',
            cell: (entry) => (
              <span className="font-mono text-xs">
                {Object.entries(entry.metadata)
                  .map(([key, value]) => `${key}=${value}`)
                  .join(' ')}
              </span>
            ),
          },
          { header: 'IP', cell: (entry) => entry.ip ?? '—' },
        ]}
      />
      <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
    </div>
  );
}
