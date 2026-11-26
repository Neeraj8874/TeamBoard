import { useMutation, useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router';
import { useAuth } from '@/shared/auth/AuthContext';
import { useSudo } from '@/shared/auth/sudo';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { Modal } from '@/shared/components/Modal';
import { Pagination } from '@/shared/components/Pagination';
import { Table } from '@/shared/components/Table';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import { adminApi, type AdminUser } from '../api';

const REASON_MIN = 10;

function ImpersonateDialog({ target, onClose }: { target: AdminUser | null; onClose: () => void }) {
  const { startImpersonation } = useAuth();
  const withSudo = useSudo();
  const navigate = useNavigate();
  const [reason, setReason] = useState('');
  const start = useMutation({
    mutationFn: (user: AdminUser) => withSudo(() => adminApi.impersonate(user.id, reason.trim())),
    onSuccess: async (grant) => {
      await startImpersonation({ accessToken: grant.accessToken, expiresAt: grant.expiresAt });
      await navigate('/');
    },
  });
  const submit = (event: FormEvent) => {
    event.preventDefault();
    if (target) {
      start.mutate(target);
    }
  };
  return (
    <Modal title={`Impersonate ${target?.email ?? ''}`} open={target !== null} onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-3">
        <p className="text-sm text-slate-600">
          You will act as this user for at most 30 minutes. Every request is audit-logged with your
          name and this reason, and security settings stay closed.
        </p>
        <FormError error={start.error} />
        <TextField
          label="Reason (e.g. a support ticket)"
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          hint={`${REASON_MIN}–500 characters.`}
          maxLength={500}
        />
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button
            type="submit"
            variant="danger"
            busy={start.isPending}
            disabled={reason.trim().length < REASON_MIN}
          >
            Start impersonating
          </Button>
        </div>
      </form>
    </Modal>
  );
}

export function AdminUsersPage() {
  const [search, setSearch] = useState('');
  const [email, setEmail] = useState('');
  const [page, setPage] = useState(0);
  const [target, setTarget] = useState<AdminUser | null>(null);
  const { data, isPending } = useQuery({
    queryKey: ['admin', 'users', email, page],
    queryFn: () => adminApi.users(email, page),
  });

  return (
    <>
      <PageHeader title="Users" />
      <Card>
        <form
          onSubmit={(event) => {
            event.preventDefault();
            setPage(0);
            setEmail(search.trim());
          }}
          className="mb-4 flex items-end gap-3"
          role="search"
        >
          <TextField
            label="Email contains"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
          <Button type="submit">Search</Button>
        </form>
        {isPending ? <Spinner /> : null}
        <Table
          caption="Users"
          rows={data?.content ?? []}
          rowKey={(user) => user.id}
          columns={[
            { header: 'Email', cell: (user) => user.email },
            { header: 'Name', cell: (user) => user.name },
            { header: 'Verified', cell: (user) => (user.emailVerified ? 'Yes' : 'No') },
            { header: 'MFA', cell: (user) => (user.mfaEnabled ? 'On' : 'Off') },
            { header: 'Locked until', cell: (user) => formatDateTime(user.lockedUntil) },
            { header: 'Created', cell: (user) => formatDateTime(user.createdAt) },
            {
              header: 'Actions',
              cell: (user) =>
                user.superAdmin ? (
                  <span className="text-xs text-slate-500">Super-admin</span>
                ) : (
                  <Button variant="link" onClick={() => setTarget(user)}>
                    Impersonate
                  </Button>
                ),
            },
          ]}
        />
        <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
      </Card>
      <ImpersonateDialog target={target} onClose={() => setTarget(null)} />
    </>
  );
}
