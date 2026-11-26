import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useParams } from 'react-router';
import { z } from 'zod';
import { ApiError, messageOf } from '@/shared/api/problem';
import { useAuth } from '@/shared/auth/AuthContext';
import { Can, useOrgId, usePermissions } from '@/shared/auth/permissions';
import { Alert } from '@/shared/components/Alert';
import { Button } from '@/shared/components/Button';
import { FormError } from '@/shared/components/FormError';
import { Card, PageHeader, Spinner } from '@/shared/components/Layout';
import { SelectField } from '@/shared/components/SelectField';
import { TextField } from '@/shared/components/TextField';
import { formatDateTime } from '@/shared/utils/format';
import { STATUSES, taskApi, taskKeys, toUpdate, type Task } from '../api';
import { canDeleteTask, canEditTask } from '../ownership';

const editSchema = z.object({
  title: z.string().trim().min(1, 'Enter a title.').max(200),
  description: z.string().max(5000),
  status: z.enum(['TODO', 'IN_PROGRESS', 'DONE']),
  assigneeId: z.string(),
  dueDate: z.string(),
});
type EditForm = z.infer<typeof editSchema>;

function EditTask({ orgId, task }: { orgId: string; task: Task }) {
  const queryClient = useQueryClient();
  const members = useQuery({
    queryKey: taskKeys.members(orgId),
    queryFn: () => taskApi.members(orgId),
  });
  const { register, handleSubmit, formState } = useForm<EditForm>({
    resolver: zodResolver(editSchema),
    values: {
      title: task.title,
      description: task.description,
      status: task.status as EditForm['status'],
      assigneeId: task.assigneeId ?? '',
      dueDate: task.dueDate ?? '',
    },
  });
  const save = useMutation({
    mutationFn: (values: EditForm) =>
      taskApi.update(
        orgId,
        task.id,
        toUpdate(task, {
          ...values,
          assigneeId: values.assigneeId || undefined,
          dueDate: values.dueDate || undefined,
        }),
      ),
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['orgs', orgId] }),
  });
  const conflict = save.error instanceof ApiError && save.error.status === 409;
  return (
    <form
      onSubmit={(event) => void handleSubmit((values) => save.mutate(values))(event)}
      className="flex flex-col gap-3"
      noValidate
    >
      {conflict ? (
        <Alert tone="warning">
          Someone changed this task meanwhile. The latest version is shown; apply your edit again.
        </Alert>
      ) : (
        <FormError error={save.error} />
      )}
      {save.isSuccess ? <Alert tone="success">Saved.</Alert> : null}
      <TextField label="Title" error={formState.errors.title?.message} {...register('title')} />
      <TextField label="Description" {...register('description')} />
      <SelectField label="Status" options={STATUSES} {...register('status')} />
      <SelectField
        label="Assignee"
        options={[
          { value: '', label: 'Unassigned' },
          ...(members.data?.content ?? []).map((member) => ({
            value: member.userId,
            label: member.name,
          })),
        ]}
        {...register('assigneeId')}
      />
      <TextField label="Due date" type="date" {...register('dueDate')} />
      <Button type="submit" busy={save.isPending} className="self-start">
        Save
      </Button>
    </form>
  );
}

const commentSchema = z.object({ body: z.string().trim().min(1, 'Write something.').max(5000) });

function Comments({ orgId, taskId }: { orgId: string; taskId: string }) {
  const { user } = useAuth();
  const permissions = usePermissions(orgId).data?.permissions ?? [];
  const queryClient = useQueryClient();
  const { data } = useQuery({
    queryKey: taskKeys.comments(orgId, taskId),
    queryFn: () => taskApi.comments(orgId, taskId),
  });
  const { register, handleSubmit, formState, reset } = useForm<z.infer<typeof commentSchema>>({
    resolver: zodResolver(commentSchema),
  });
  const invalidate = () =>
    queryClient.invalidateQueries({ queryKey: taskKeys.comments(orgId, taskId) });
  const add = useMutation({
    mutationFn: (body: string) => taskApi.addComment(orgId, taskId, body),
    onSuccess: async () => {
      reset({ body: '' });
      await invalidate();
    },
  });
  const remove = useMutation({
    mutationFn: (id: string) => taskApi.removeComment(orgId, id),
    onSettled: invalidate,
  });
  const canDelete = (authorId: string) =>
    permissions.includes('comment:delete-any') ||
    (permissions.includes('comment:delete-own') && authorId === user?.id);

  return (
    <div className="flex flex-col gap-4">
      {remove.error ? <Alert tone="error">{messageOf(remove.error)}</Alert> : null}
      <ul className="flex flex-col gap-3">
        {data?.content.map((comment) => (
          <li key={comment.id} className="rounded-md border border-slate-200 p-3">
            <p className="whitespace-pre-wrap text-sm">{comment.body}</p>
            <div className="mt-2 flex items-center gap-3 text-xs text-slate-500">
              <span>{formatDateTime(comment.createdAt)}</span>
              {canDelete(comment.authorId) ? (
                <Button variant="link" onClick={() => remove.mutate(comment.id)}>
                  Delete
                </Button>
              ) : null}
            </div>
          </li>
        ))}
      </ul>
      {data?.content.length === 0 ? (
        <p className="text-sm text-slate-500">No comments yet.</p>
      ) : null}
      <Can permission="comment:create">
        <form
          onSubmit={(event) => void handleSubmit((values) => add.mutate(values.body))(event)}
          className="flex flex-col gap-2"
          noValidate
        >
          <FormError error={add.error} />
          <TextField
            label="Add a comment"
            error={formState.errors.body?.message}
            {...register('body')}
          />
          <Button type="submit" busy={add.isPending} className="self-start">
            Comment
          </Button>
        </form>
      </Can>
    </div>
  );
}

export function TaskDetailPage() {
  const orgId = useOrgId();
  const { taskId = '' } = useParams();
  const navigate = useNavigate();
  const { user } = useAuth();
  const permissions = usePermissions(orgId).data?.permissions ?? [];
  const {
    data: task,
    isPending,
    error,
  } = useQuery({
    queryKey: taskKeys.one(orgId, taskId),
    queryFn: () => taskApi.get(orgId, taskId),
  });
  const remove = useMutation({
    mutationFn: () => taskApi.remove(orgId, taskId),
    onSuccess: () =>
      navigate(task ? `/orgs/${orgId}/projects/${task.projectId}` : `/orgs/${orgId}`),
  });

  if (isPending) {
    return <Spinner />;
  }
  if (!task) {
    return <Alert tone="error">{messageOf(error)}</Alert>;
  }
  const editable = canEditTask(permissions, user?.id, task);
  return (
    <>
      <PageHeader
        title={task.title}
        actions={
          canDeleteTask(permissions, user?.id, task) ? (
            <Button
              variant="danger"
              busy={remove.isPending}
              onClick={() => {
                if (window.confirm('Delete this task and its comments?')) {
                  remove.mutate();
                }
              }}
            >
              Delete task
            </Button>
          ) : undefined
        }
      />
      <Link
        to={`/orgs/${orgId}/projects/${task.projectId}`}
        className="mb-4 inline-block text-sm text-indigo-700 underline"
      >
        Back to the board
      </Link>
      <FormError error={remove.error} />
      <div className="grid gap-6 md:grid-cols-2">
        <Card title="Details">
          {editable ? (
            <EditTask orgId={orgId} task={task} />
          ) : (
            <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-2 text-sm">
              <dt className="font-medium">Status</dt>
              <dd>
                {STATUSES.find((status) => status.value === task.status)?.label ?? task.status}
              </dd>
              <dt className="font-medium">Description</dt>
              <dd className="whitespace-pre-wrap">{task.description || '—'}</dd>
              <dt className="font-medium">Due</dt>
              <dd>{task.dueDate ?? '—'}</dd>
            </dl>
          )}
        </Card>
        <Card title="Comments">
          <Comments orgId={orgId} taskId={taskId} />
        </Card>
      </div>
    </>
  );
}
