import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { useNavigate } from 'react-router';
import { z } from 'zod';
import { Can, useOrgId } from '@/shared/auth/permissions';
import { useSudo } from '@/shared/auth/sudo';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader } from '@/shared/components/Layout';
import { Modal } from '@/shared/components/Modal';
import { SelectField } from '@/shared/components/SelectField';
import { TextField } from '@/shared/components/TextField';
import { orgApi, orgKeys } from '../api';

const renameSchema = z.object({ name: z.string().trim().min(1, 'Enter a name.').max(100) });

function RenameForm({ orgId, name }: { orgId: string; name: string }) {
  const queryClient = useQueryClient();
  const { register, handleSubmit, formState } = useForm<z.infer<typeof renameSchema>>({
    resolver: zodResolver(renameSchema),
    values: { name },
  });
  const rename = useMutation({
    mutationFn: (values: z.infer<typeof renameSchema>) => orgApi.rename(orgId, values.name),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['orgs'] }),
  });
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => rename.mutate(values))(event)}
      className="flex flex-col gap-3"
      noValidate
    >
      <FormError error={rename.error} />
      {rename.isSuccess ? <Alert tone="success">Saved.</Alert> : null}
      <TextField
        label="Organization name"
        error={formState.errors.name?.message}
        {...register('name')}
      />
      <Button type="submit" busy={rename.isPending} className="self-start">
        Save
      </Button>
    </form>
  );
}

function TransferOwnership({ orgId }: { orgId: string }) {
  const queryClient = useQueryClient();
  const withSudo = useSudo();
  const [newOwnerId, setNewOwnerId] = useState('');
  const { data } = useQuery({
    queryKey: orgKeys.members(orgId),
    queryFn: () => orgApi.members(orgId),
  });
  const candidates = (data?.content ?? []).filter((member) => member.role !== 'OWNER');
  const transfer = useMutation({
    mutationFn: () => withSudo(() => orgApi.transfer(orgId, newOwnerId)),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['orgs'] }),
  });
  return (
    <div className="flex flex-col gap-3">
      <p className="text-sm text-slate-600">
        The new owner gets full control; you become an admin. You will be asked to confirm your
        password.
      </p>
      <FormError error={transfer.error} />
      {transfer.isSuccess ? <Alert tone="success">Ownership transferred.</Alert> : null}
      <SelectField
        label="New owner"
        value={newOwnerId}
        onChange={(event) => setNewOwnerId(event.target.value)}
        options={[
          { value: '', label: 'Choose a member' },
          ...candidates.map((m) => ({ value: m.userId, label: `${m.name} (${m.email})` })),
        ]}
      />
      <Button
        variant="danger"
        disabled={!newOwnerId}
        busy={transfer.isPending}
        onClick={() => transfer.mutate()}
        className="self-start"
      >
        Transfer ownership
      </Button>
    </div>
  );
}

function DeleteOrg({ orgId, name }: { orgId: string; name: string }) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const withSudo = useSudo();
  const [open, setOpen] = useState(false);
  const [typed, setTyped] = useState('');
  const remove = useMutation({
    mutationFn: () => withSudo(() => orgApi.remove(orgId)),
    onSuccess: async () => {
      setOpen(false);
      queryClient.removeQueries({ queryKey: ['orgs', orgId] });
      await queryClient.invalidateQueries({ queryKey: orgKeys.mine });
      await navigate('/');
    },
  });
  return (
    <>
      <p className="mb-3 text-sm text-slate-600">
        Deletes the organization and everything in it, for every member, permanently.
      </p>
      <Button variant="danger" onClick={() => setOpen(true)}>
        Delete organization
      </Button>
      <Modal title="Delete organization?" open={open} onClose={() => setOpen(false)}>
        <FormError error={remove.error} />
        <TextField
          label={`Type "${name}" to confirm`}
          value={typed}
          onChange={(event) => setTyped(event.target.value)}
        />
        <div className="flex justify-end gap-2">
          <Button variant="secondary" onClick={() => setOpen(false)}>
            Cancel
          </Button>
          <Button
            variant="danger"
            disabled={typed !== name}
            busy={remove.isPending}
            onClick={() => remove.mutate()}
          >
            Delete forever
          </Button>
        </div>
      </Modal>
    </>
  );
}

export function OrgSettingsPage() {
  const orgId = useOrgId();
  const { data: org } = useQuery({
    queryKey: orgKeys.one(orgId),
    queryFn: () => orgApi.get(orgId),
  });
  if (!org) {
    return null;
  }
  return (
    <>
      <PageHeader title="Organization settings" />
      <div className="flex flex-col gap-6">
        <Can
          permission="org:update"
          fallback={
            <p className="text-sm text-slate-600">
              Only owners and admins can change these settings.
            </p>
          }
        >
          <Card title="Name">
            <RenameForm orgId={orgId} name={org.name} />
          </Card>
        </Can>
        <Can permission="org:transfer-ownership">
          <Card title="Transfer ownership">
            <TransferOwnership orgId={orgId} />
          </Card>
        </Can>
        <Can permission="org:delete">
          <Card title="Danger zone">
            <DeleteOrg orgId={orgId} name={org.name} />
          </Card>
        </Can>
      </div>
    </>
  );
}
