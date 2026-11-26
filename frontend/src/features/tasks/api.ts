import { api } from '@/shared/api/http';
import type { Api, Page } from '@/shared/api/types';

export type Task = Api<'TaskResponse'>;
export type TaskStatus = Api<'UpdateTaskRequest'>['status'];
export type Comment = Api<'CommentResponse'>;
export type Member = Api<'MemberResponse'>;

export const STATUSES: readonly { value: TaskStatus; label: string }[] = [
  { value: 'TODO', label: 'To do' },
  { value: 'IN_PROGRESS', label: 'In progress' },
  { value: 'DONE', label: 'Done' },
];

export const taskKeys = {
  board: (orgId: string, projectId: string) =>
    ['orgs', orgId, 'projects', projectId, 'tasks'] as const,
  one: (orgId: string, taskId: string) => ['orgs', orgId, 'tasks', taskId] as const,
  comments: (orgId: string, taskId: string) =>
    ['orgs', orgId, 'tasks', taskId, 'comments'] as const,
  members: (orgId: string) => ['orgs', orgId, 'members', 'all'] as const,
  project: (orgId: string, projectId: string) =>
    ['orgs', orgId, 'projects', 'one', projectId] as const,
};

/** The fields `PUT /tasks/{id}` needs, from a task as loaded (optimistic locking via `version`). */
export function toUpdate(
  task: Task,
  changes: Partial<Api<'UpdateTaskRequest'>>,
): Api<'UpdateTaskRequest'> {
  return {
    title: task.title,
    description: task.description,
    status: task.status as TaskStatus,
    assigneeId: task.assigneeId ?? undefined,
    dueDate: task.dueDate ?? undefined,
    version: task.version,
    ...changes,
  };
}

export const taskApi = {
  project: (orgId: string, projectId: string) =>
    api<Api<'ProjectResponse'>>('GET', `/api/orgs/${orgId}/projects/${projectId}`),
  /** One page of 100 (the API's maximum) per board. */
  board: (orgId: string, projectId: string) =>
    api<Page<Task>>('GET', `/api/orgs/${orgId}/projects/${projectId}/tasks`, {
      query: { size: 100 },
    }),
  create: (orgId: string, projectId: string, body: Api<'TaskRequest'>) =>
    api<Task>('POST', `/api/orgs/${orgId}/projects/${projectId}/tasks`, { body }),
  get: (orgId: string, taskId: string) => api<Task>('GET', `/api/orgs/${orgId}/tasks/${taskId}`),
  update: (orgId: string, taskId: string, body: Api<'UpdateTaskRequest'>) =>
    api<Task>('PUT', `/api/orgs/${orgId}/tasks/${taskId}`, { body }),
  remove: (orgId: string, taskId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/tasks/${taskId}`),
  comments: (orgId: string, taskId: string) =>
    api<Page<Comment>>('GET', `/api/orgs/${orgId}/tasks/${taskId}/comments`, {
      query: { size: 100 },
    }),
  addComment: (orgId: string, taskId: string, body: string) =>
    api<Comment>('POST', `/api/orgs/${orgId}/tasks/${taskId}/comments`, { body: { body } }),
  removeComment: (orgId: string, commentId: string) =>
    api<undefined>('DELETE', `/api/orgs/${orgId}/comments/${commentId}`),
  members: (orgId: string) =>
    api<Page<Member>>('GET', `/api/orgs/${orgId}/members`, { query: { size: 100 } }),
};
