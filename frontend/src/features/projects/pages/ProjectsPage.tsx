import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link } from 'react-router';
import { z } from 'zod';
import { messageOf } from '@/shared/api/problem';
import { Can, useOrgId } from '@/shared/auth/permissions';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { Pagination } from '@/shared/components/Pagination';
import { Table } from '@/shared/components/Table';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import { projectApi, projectKeys, type Project } from '../api';

const schema = z.object({
  name: z.string().trim().min(1, 'Enter a name.').max(100),
  description: z.string().max(2000),
});
type Form = z.infer<typeof schema>;

function CreateProject({ orgId }: { orgId: string }) {
  const queryClient = useQueryClient();
  const { register, handleSubmit, formState, reset } = useForm<Form>({
    resolver: zodResolver(schema),
    defaultValues: { name: '', description: '' },
  });
  const create = useMutation({
    mutationFn: (values: Form) => projectApi.create(orgId, { ...values, archived: false }),
    onSuccess: async () => {
      reset();
      await queryClient.invalidateQueries({ queryKey: ['orgs', orgId, 'projects'] });
    },
  });
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => create.mutate(values))(event)}
      className="flex flex-col gap-3"
      noValidate
    >
      <FormError error={create.error} />
      <TextField label="Name" error={formState.errors.name?.message} {...register('name')} />
      <TextField
        label="Description"
        error={formState.errors.description?.message}
        {...register('description')}
      />
      <Button type="submit" busy={create.isPending} className="self-start">
        Create project
      </Button>
    </form>
  );
}

export function ProjectsPage() {
  const orgId = useOrgId();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const { data, isPending } = useQuery({
    queryKey: projectKeys.list(orgId, page),
    queryFn: () => projectApi.list(orgId, page),
  });
  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['orgs', orgId, 'projects'] });
  const toggleArchive = useMutation({
    mutationFn: (project: Project) =>
      projectApi.update(orgId, project.id, {
        name: project.name,
        description: project.description,
        archived: project.archivedAt === null,
      }),
    onSettled: invalidate,
  });
  const remove = useMutation({
    mutationFn: (id: string) => projectApi.remove(orgId, id),
    onSettled: invalidate,
  });

  return (
    <>
      <PageHeader title="Projects" />
      <div className="flex flex-col gap-6">
        <Card title="Projects">
          {isPending ? <Spinner /> : null}
          {(toggleArchive.error ?? remove.error) ? (
            <Alert tone="error">{messageOf(toggleArchive.error ?? remove.error)}</Alert>
          ) : null}
          <Table
            caption="Projects"
            rows={data?.content ?? []}
            rowKey={(project) => project.id}
            empty="No projects yet."
            columns={[
              {
                header: 'Name',
                cell: (project) => (
                  <Link
                    to={`/orgs/${orgId}/projects/${project.id}`}
                    className="font-medium text-indigo-700 underline"
                  >
                    {project.name}
                  </Link>
                ),
              },
              { header: 'Description', cell: (project) => project.description },
              { header: 'Status', cell: (project) => (project.archivedAt ? 'Archived' : 'Active') },
              { header: 'Created', cell: (project) => formatDateTime(project.createdAt) },
              {
                header: 'Actions',
                cell: (project) => (
                  <div className="flex gap-3">
                    <Can permission="project:update">
                      <Button variant="link" onClick={() => toggleArchive.mutate(project)}>
                        {project.archivedAt ? 'Unarchive' : 'Archive'}
                      </Button>
                    </Can>
                    <Can permission="project:delete">
                      <Button
                        variant="link"
                        onClick={() => {
                          if (window.confirm(`Delete ${project.name} and all its tasks?`)) {
                            remove.mutate(project.id);
                          }
                        }}
                      >
                        Delete
                      </Button>
                    </Can>
                  </div>
                ),
              },
            ]}
          />
          <Pagination page={page} totalPages={data?.totalPages ?? 0} onChange={setPage} />
        </Card>
        <Can permission="project:create">
          <Card title="New project">
            <CreateProject orgId={orgId} />
          </Card>
        </Can>
      </div>
    </>
  );
}
