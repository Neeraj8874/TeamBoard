import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { messageOf } from '@/shared/api/problem';
import { useOrgId, usePermissions } from '@/shared/auth/permissions';
import { useSudo } from '@/shared/auth/sudo';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { Pagination } from '@/shared/components/Pagination';
import { Table } from '@/shared/components/Table';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import { apiKeyApi, NON_DELEGABLE, type CreatedApiKey } from '../api';

function NewKey({ orgId, onCreated }: { orgId: string; onCreated: (key: CreatedApiKey) => void }) {
  const withSudo = useSudo();
  const queryClient = useQueryClient();
  const delegable = (usePermissions(orgId).data?.permissions ?? []).filter(
    (code) => !NON_DELEGABLE.includes(code),
  );
  const [name, setName] = useState('');
  const [scopes, setScopes] = useState<string[]>([]);
  const [expiresOn, setExpiresOn] = useState('');
  const create = useMutation({
    mutationFn: () =>
      withSudo(() =>
        apiKeyApi.create(orgId, {
          name: name.trim(),
          scopes,
          expiresAt: expiresOn ? new Date(`${expiresOn}T23:59:59`).toISOString() : undefined,
        }),
      ),
    onSuccess: async (created) => {
      onCreated(created);
      setName('');
      setScopes([]);
      setExpiresOn('');
      await queryClient.invalidateQueries({ queryKey: ['orgs', orgId, 'api-keys'] });
    },
  });
  const submit = (event: FormEvent) => {
    event.preventDefault();
    create.mutate();
  };
  const toggle = (code: string) =>
    setScopes((current) =>
      current.includes(code) ? current.filter((scope) => scope !== code) : [...current, code],
    );

  return (
    <form onSubmit={submit} className="flex flex-col gap-3">
      <FormError error={create.error} />
      <TextField
        label="Name"
        value={name}
        onChange={(event) => setName(event.target.value)}
        required
        maxLength={100}
      />
      <fieldset className="flex flex-col gap-1">
        <legend className="mb-1 text-sm font-medium text-slate-700">
          Scopes (only permissions you hold)
        </legend>
        <div className="grid grid-cols-2 gap-1 sm:grid-cols-3">
          {delegable.map((code) => (
            <label key={code} className="flex items-center gap-2 font-mono text-xs">
              <input
                type="checkbox"
                checked={scopes.includes(code)}
                onChange={() => toggle(code)}
              />
              {code}
            </label>
          ))}
        </div>
      </fieldset>
      <TextField
        label="Expires on (optional)"
        type="date"
        value={expiresOn}
        min={new Date().toISOString().slice(0, 10)}
        onChange={(event) => setExpiresOn(event.target.value)}
      />
      <Button
        type="submit"
        busy={create.isPending}
        disabled={!name.trim() || scopes.length === 0}
        className="self-start"
      >
        Create key
      </Button>
    </form>
  );
}

export function ApiKeysPage() {
  const orgId = useOrgId();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [created, setCreated] = useState<CreatedApiKey | null>(null);
  const { data, isPending } = useQuery({
    queryKey: ['orgs', orgId, 'api-keys', page],
    queryFn: () => apiKeyApi.list(orgId, page),
  });
  const revoke = useMutation({
    mutationFn: (keyId: string) => apiKeyApi.revoke(orgId, keyId),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['orgs', orgId, 'api-keys'] }),
  });

  return (
    <>
      <PageHeader title="API keys" />
      <div className="flex flex-col gap-6">
        {created ? (
          <Alert tone="success">
            <p className="mb-2">
              Key <strong>{created.apiKey.name}</strong> created. Copy it now: it will not be shown
              again.
            </p>
            <code className="block break-all rounded bg-white p-2 font-mono text-xs">
              {created.key}
            </code>
            <div className="mt-2 flex gap-2">
              <Button
                variant="secondary"
                onClick={() => void navigator.clipboard.writeText(created.key)}
              >
                Copy
              </Button>
              <Button variant="secondary" onClick={() => setCreated(null)}>
                Done
              </Button>
            </div>
          </Alert>
        ) : null}
        <Card title="Keys">
          {isPending ? <Spinner /> : null}
          {revoke.error ? <Alert tone="error">{messageOf(revoke.error)}</Alert> : null}
          <Table
            caption="API keys"
            rows={data?.content ?? []}
            rowKey={(key) => key.id}
            empty="No API keys."
            columns={[
              { header: 'Name', cell: (key) => key.name },
              {
                header: 'Prefix',
                cell: (key) => <code className="font-mono text-xs">tb_live_{key.prefix}_…</code>,
              },
              {
                header: 'Scopes',
                cell: (key) => <span className="font-mono text-xs">{key.scopes.join(', ')}</span>,
              },
              { header: 'Status', cell: (key) => key.status },
              { header: 'Last used', cell: (key) => formatDateTime(key.lastUsedAt) },
              { header: 'Expires', cell: (key) => formatDateTime(key.expiresAt) },
              {
                header: 'Actions',
                cell: (key) =>
                  key.status === 'ACTIVE' ? (
                    <Button
                      variant="link"
                      onClick={() => {
                        if (
                          window.confirm(`Revoke ${key.name}? Requests using it will fail at once.`)
                        ) {
                          revoke.mutate(key.id);
                        }
                      }}
                    >
                      Revoke
                    </Button>
                  ) : null,
              },
            ]}
          />
          <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
        </Card>
        <Card title="New key">
          <NewKey orgId={orgId} onCreated={setCreated} />
        </Card>
      </div>
    </>
  );
}
