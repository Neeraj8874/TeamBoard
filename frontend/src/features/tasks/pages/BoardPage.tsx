import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Link, useParams } from 'react-router';
import { z } from 'zod';
import { messageOf } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Can, useOrgId, usePermissions } from '@/shared/auth/permissions';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { TextField } from '@/shared/components/TextField';
import { STATUSES, taskApi, taskKeys, toUpdate, type Task, type TaskStatus } from '../api';
import { canEditTask } from '../ownership';

const schema = z.object({
  title: z.string().trim().min(1, 'Enter a title.').max(200),
  description: z.string().max(5000),
});
type Form = z.infer<typeof schema>;

function NewTask({ orgId, projectId }: { orgId: string; projectId: string }) {
  const queryClient = useQueryClient();
  const { register, handleSubmit, formState, reset } = useForm<Form>({
    resolver: zodResolver(schema),
    defaultValues: { title: '', description: '' },
  });
  const create = useMutation({
    mutationFn: (values: Form) => taskApi.create(orgId, projectId, values),
    onSuccess: async () => {
      reset();
      await queryClient.invalidateQueries({ queryKey: taskKeys.board(orgId, projectId) });
    },
  });
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => create.mutate(values))(event)}
      className="flex flex-wrap items-end gap-3"
      noValidate
    >
      <TextField label="Title" error={formState.errors.title?.message} {...register('title')} />
      <TextField label="Description" {...register('description')} />
      <Button type="submit" busy={create.isPending}>
        Add task
      </Button>
      <FormError error={create.error} />
    </form>
  );
}

function TaskCard({
  orgId,
  projectId,
  task,
  editable,
}: {
  orgId: string;
  projectId: string;
  task: Task;
  editable: boolean;
}) {
  const queryClient = useQueryClient();
  const move = useMutation({
    mutationFn: (status: TaskStatus) => taskApi.update(orgId, task.id, toUpdate(task, { status })),
    onSettled: () => queryClient.invalidateQueries({ queryKey: taskKeys.board(orgId, projectId) }),
  });
  return (
    <li className="rounded-md border border-slate-200 bg-white p-3 shadow-sm">
      <Link
        to={`/orgs/${orgId}/tasks/${task.id}`}
        className="font-medium text-indigo-700 underline"
      >
        {task.title}
      </Link>
      {editable ? (
        <label className="mt-2 flex items-center gap-2 text-xs text-slate-600">
          Status
          <select
            value={task.status}
            onChange={(event) => move.mutate(event.target.value as TaskStatus)}
            className="rounded border border-slate-300 bg-white px-1 py-0.5"
          >
            {STATUSES.map((status) => (
              <option key={status.value} value={status.value}>
                {status.label}
              </option>
            ))}
          </select>
        </label>
      ) : null}
      {move.error ? <p className="mt-1 text-xs text-red-700">{messageOf(move.error)}</p> : null}
    </li>
  );
}

export function BoardPage() {
  const orgId = useOrgId();
  const { projectId = '' } = useParams();
  const { user } = useAuth();
  const permissions = usePermissions(orgId).data?.permissions ?? [];
  const project = useQuery({
    queryKey: taskKeys.project(orgId, projectId),
    queryFn: () => taskApi.project(orgId, projectId),
  });
  const { data, isPending, error } = useQuery({
    queryKey: taskKeys.board(orgId, projectId),
    queryFn: () => taskApi.board(orgId, projectId),
  });
  const tasks = data?.content ?? [];

  return (
    <>
      <PageHeader title={project.data?.name ?? 'Board'} />
      {error ? <Alert tone="error">{messageOf(error)}</Alert> : null}
      <Can permission="task:create">
        <Card>
          <NewTask orgId={orgId} projectId={projectId} />
        </Card>
      </Can>
      {isPending ? <Spinner /> : null}
      <div className="mt-6 grid gap-4 md:grid-cols-3">
        {STATUSES.map((status) => (
          <section
            key={status.value}
            aria-label={status.label}
            className="rounded-lg bg-slate-100 p-3"
          >
            <h2 className="mb-3 font-semibold">{status.label}</h2>
            <ul className="flex flex-col gap-2">
              {tasks
                .filter((task) => task.status === status.value)
                .map((task) => (
                  <TaskCard
                    key={task.id}
                    orgId={orgId}
                    projectId={projectId}
                    task={task}
                    editable={canEditTask(permissions, user?.id, task)}
                  />
                ))}
            </ul>
          </section>
        ))}
      </div>
    </>
  );
}
