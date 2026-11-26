import type { Task } from './api';

/**
 * Mirrors the server's TaskPolicy (ADR-0013) so the UI shows only possible actions: `task:update`
 * edits any task, `task:update-own` only tasks one created or is assigned; `task:delete-own` only
 * tasks one created. The server re-checks every request.
 */
export function canEditTask(
  permissions: string[],
  userId: string | undefined,
  task: Task,
): boolean {
  return (
    permissions.includes('task:update') ||
    (permissions.includes('task:update-own') &&
      (task.createdBy === userId || task.assigneeId === userId))
  );
}

export function canDeleteTask(
  permissions: string[],
  userId: string | undefined,
  task: Task,
): boolean {
  return (
    permissions.includes('task:delete') ||
    (permissions.includes('task:delete-own') && task.createdBy === userId)
  );
}
