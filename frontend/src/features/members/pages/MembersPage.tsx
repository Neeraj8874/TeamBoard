import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { messageOf } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Can, useOrgId, usePermissions } from '@/shared/auth/permissions';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { Pagination } from '@/shared/components/Pagination';
import { SelectField } from '@/shared/components/SelectField';
import { Table } from '@/shared/components/Table';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import { memberApi, memberKeys, type AssignableRole, type Member } from '../api';

const ROLE_OPTIONS = [
  { value: 'ADMIN', label: 'Admin' },
  { value: 'MEMBER', label: 'Member' },
  { value: 'VIEWER', label: 'Viewer' },
] as const;

/**
 * Roles the caller may hand out, mirroring the server's rule (ADR-0015) so the UI offers only
 * sensible choices: an OWNER may grant ADMIN; an ADMIN only MEMBER or VIEWER.
 */
function assignableBy(role: string | undefined) {
  return role === 'OWNER'
    ? ROLE_OPTIONS
    : ROLE_OPTIONS.filter((option) => option.value !== 'ADMIN');
}

/** Whether the caller may manage `member` (server rule: never oneself or the owner; admins only lower roles). */
function canManage(
  callerRole: string | undefined,
  callerId: string | undefined,
  member: Member,
): boolean {
  if (member.userId === callerId || member.role === 'OWNER') {
    return false;
  }
  return callerRole === 'OWNER' || (callerRole === 'ADMIN' && member.role !== 'ADMIN');
}

function MembersTable({ orgId }: { orgId: string }) {
  const { user } = useAuth();
  const { data: me } = usePermissions(orgId);
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const { data, isPending } = useQuery({
    queryKey: memberKeys.members(orgId, page),
    queryFn: () => memberApi.list(orgId, page),
  });
  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['orgs', orgId] });
  const changeRole = useMutation({
    mutationFn: ({ userId, role }: { userId: string; role: AssignableRole }) =>
      memberApi.changeRole(orgId, userId, role),
    onSettled: invalidate,
  });
  const remove = useMutation({
    mutationFn: (userId: string) => memberApi.remove(orgId, userId),
    onSettled: invalidate,
  });

  if (isPending) {
    return <Spinner />;
  }
  return (
    <>
      {changeRole.error ? <Alert tone="error">{messageOf(changeRole.error)}</Alert> : null}
      {remove.error ? <Alert tone="error">{messageOf(remove.error)}</Alert> : null}
      <Table
        caption="Members"
        rows={data?.content ?? []}
        rowKey={(member) => member.userId}
        columns={[
          { header: 'Name', cell: (member) => member.name },
          { header: 'Email', cell: (member) => member.email },
          {
            header: 'Role',
            cell: (member) =>
              canManage(me?.role, user?.id, member) &&
              me?.permissions.includes('member:update-role') ? (
                <SelectField
                  label={`Role of ${member.name}`}
                  className="[&>label]:sr-only"
                  value={member.role}
                  onChange={(event) =>
                    changeRole.mutate({
                      userId: member.userId,
                      role: event.target.value as AssignableRole,
                    })
                  }
                  options={[
                    ...assignableBy(me.role),
                    ...(assignableBy(me.role).some((option) => option.value === member.role)
                      ? []
                      : [{ value: member.role, label: member.role }]),
                  ]}
                />
              ) : (
                member.role
              ),
          },
          { header: 'Joined', cell: (member) => formatDateTime(member.joinedAt) },
          {
            header: 'Actions',
            cell: (member) =>
              canManage(me?.role, user?.id, member) && me?.permissions.includes('member:remove') ? (
                <Button
                  variant="link"
                  onClick={() => {
                    if (window.confirm(`Remove ${member.name} from the organization?`)) {
                      remove.mutate(member.userId);
                    }
                  }}
                >
                  Remove
                </Button>
              ) : null,
          },
        ]}
      />
      <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
    </>
  );
}

const inviteSchema = z.object({
  email: z.email('Enter a valid email address.').max(254),
  role: z.enum(['ADMIN', 'MEMBER', 'VIEWER']),
});
type InviteForm = z.infer<typeof inviteSchema>;

function Invitations({ orgId }: { orgId: string }) {
  const { data: me } = usePermissions(orgId);
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const { data } = useQuery({
    queryKey: memberKeys.invitations(orgId, page),
    queryFn: () => memberApi.invitations(orgId, page),
  });
  const { register, handleSubmit, formState, reset } = useForm<InviteForm>({
    resolver: zodResolver(inviteSchema),
    defaultValues: { role: 'MEMBER' },
  });
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: ['orgs', orgId, 'invitations'] });
  const invite = useMutation({
    mutationFn: (values: InviteForm) => memberApi.invite(orgId, values.email, values.role),
    onSuccess: async () => {
      reset({ email: '', role: 'MEMBER' });
      await invalidate();
    },
  });
  const revoke = useMutation({
    mutationFn: (id: string) => memberApi.revoke(orgId, id),
    onSettled: invalidate,
  });

  return (
    <div className="flex flex-col gap-4">
      <form
        onSubmit={(event) => void handleSubmit((values) => invite.mutate(values))(event)}
        className="flex flex-wrap items-end gap-3"
        noValidate
      >
        <TextField
          label="Email"
          type="email"
          error={formState.errors.email?.message}
          {...register('email')}
        />
        <SelectField label="Role" options={assignableBy(me?.role)} {...register('role')} />
        <Button type="submit" busy={invite.isPending}>
          Send invitation
        </Button>
      </form>
      <FormError error={invite.error ?? revoke.error} />
      {invite.isSuccess ? (
        <Alert tone="success">Invitation sent. It is valid for 72 hours.</Alert>
      ) : null}
      <Table
        caption="Invitations"
        rows={data?.content ?? []}
        rowKey={(invitation) => invitation.id}
        empty="No invitations."
        columns={[
          { header: 'Email', cell: (invitation) => invitation.email },
          { header: 'Role', cell: (invitation) => invitation.role },
          { header: 'Status', cell: (invitation) => invitation.status },
          { header: 'Expires', cell: (invitation) => formatDateTime(invitation.expiresAt) },
          {
            header: 'Actions',
            cell: (invitation) =>
              invitation.status === 'PENDING' ? (
                <Button variant="link" onClick={() => revoke.mutate(invitation.id)}>
                  Revoke
                </Button>
              ) : null,
          },
        ]}
      />
      <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
    </div>
  );
}

export function MembersPage() {
  const orgId = useOrgId();
  return (
    <>
      <PageHeader title="Members" />
      <div className="flex flex-col gap-6">
        <Card title="Members">
          <MembersTable orgId={orgId} />
        </Card>
        <Can permission="member:invite">
          <Card title="Invitations">
            <Invitations orgId={orgId} />
          </Card>
        </Can>
      </div>
    </>
  );
}
