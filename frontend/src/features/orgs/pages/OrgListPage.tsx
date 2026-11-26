import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router';
import { z } from 'zod';
import { useAuth } from '@/shared/auth/AuthContext';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { orgApi, orgKeys } from '../api';

const schema = z.object({ name: z.string().trim().min(1, 'Enter a name.').max(100) });
type Form = z.infer<typeof schema>;

export function OrgListPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const { data, isPending } = useQuery({ queryKey: orgKeys.mine, queryFn: orgApi.listMine });
  const { register, handleSubmit, formState, reset } = useForm<Form>({
    resolver: zodResolver(schema),
  });
  const create = useMutation({
    mutationFn: (values: Form) => orgApi.create(values.name),
    onSuccess: async (org) => {
      reset();
      await queryClient.invalidateQueries({ queryKey: orgKeys.mine });
      await navigate(`/orgs/${org.id}`);
    },
  });

  return (
    <>
      <PageHeader title="Your organizations" />
      <div className="grid gap-6 md:grid-cols-2">
        <Card title="Organizations">
          {isPending ? <Spinner /> : null}
          {data?.content.length === 0 ? (
            <p className="text-sm text-slate-500">You are not a member of any organization yet.</p>
          ) : null}
          <ul className="divide-y divide-slate-100">
            {data?.content.map((org) => (
              <li key={org.id} className="flex items-center justify-between py-2">
                <Link to={`/orgs/${org.id}`} className="font-medium text-indigo-700 underline">
                  {org.name}
                </Link>
                <span className="text-xs uppercase text-slate-500">{org.role}</span>
              </li>
            ))}
          </ul>
        </Card>
        <Card title="Create an organization">
          {user?.emailVerified === false ? (
            <Alert tone="warning">Verify your email address before creating an organization.</Alert>
          ) : (
            <form
              onSubmit={(event) => void handleSubmit((values) => create.mutate(values))(event)}
              className="flex flex-col gap-3"
              noValidate
            >
              <FormError error={create.error} />
              <TextField
                label="Name"
                error={formState.errors.name?.message}
                {...register('name')}
              />
              <Button type="submit" busy={create.isPending}>
                Create
              </Button>
            </form>
          )}
        </Card>
      </div>
    </>
  );
}
