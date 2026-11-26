import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { messageOf } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { Table } from '@/shared/components/Table';
import { formatDateTime } from '@/shared/utils/format';
import { accountApi, accountKeys } from '../api';

export function Sessions() {
  const { signOut } = useAuth();
  const queryClient = useQueryClient();
  const { data } = useQuery({ queryKey: accountKeys.sessions, queryFn: accountApi.sessions });
  const revoke = useMutation({
    mutationFn: accountApi.revokeSession,
    onSettled: () => queryClient.invalidateQueries({ queryKey: accountKeys.sessions }),
  });
  const revokeAll = useMutation({
    mutationFn: accountApi.revokeAllSessions,
    onSuccess: () => signOut(),
  });

  return (
    <div className="flex flex-col gap-3">
      {(revoke.error ?? revokeAll.error) ? (
        <Alert tone="error">{messageOf(revoke.error ?? revokeAll.error)}</Alert>
      ) : null}
      <Table
        caption="Your sessions"
        rows={data?.content ?? []}
        rowKey={(session) => session.id}
        columns={[
          { header: 'Device', cell: (session) => session.userAgent },
          { header: 'IP address', cell: (session) => session.ipAddress },
          { header: 'Signed in', cell: (session) => formatDateTime(session.signedInAt) },
          { header: 'Last active', cell: (session) => formatDateTime(session.lastActiveAt) },
          {
            header: 'Actions',
            cell: (session) =>
              session.current ? (
                <span className="text-xs font-medium text-green-700">This device</span>
              ) : (
                <Button variant="link" onClick={() => revoke.mutate(session.id)}>
                  Sign out
                </Button>
              ),
          },
        ]}
      />
      <Button
        variant="danger"
        busy={revokeAll.isPending}
        onClick={() => revokeAll.mutate()}
        className="self-start"
      >
        Sign out everywhere
      </Button>
    </div>
  );
}
