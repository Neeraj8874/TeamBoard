package com.teamboard.task.domain;

import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Permission;

/**
 * Ownership rules for tasks: the {@code *_OWN} permissions, decided on the loaded task.
 *
 * <ul>
 *   <li>Update: {@code task:update}, or {@code task:update-own} when the caller created the task or
 *       is its assignee (so a member can move the tasks they work on across the board).
 *   <li>Delete: {@code task:delete}, or {@code task:delete-own} when the caller created it. Being
 *       assigned does not make a task yours to delete.
 * </ul>
 *
 * See ADR-0013.
 */
public final class TaskPolicy {

  private TaskPolicy() {}

  public static boolean canUpdate(Actor actor, Task task) {
    return actor.has(Permission.TASK_UPDATE)
        || actor.has(Permission.TASK_UPDATE_OWN)
            && (isCreator(actor, task) || isAssignee(actor, task));
  }

  public static boolean canDelete(Actor actor, Task task) {
    return actor.has(Permission.TASK_DELETE)
        || actor.has(Permission.TASK_DELETE_OWN) && isCreator(actor, task);
  }

  private static boolean isCreator(Actor actor, Task task) {
    return actor.is(task.createdBy());
  }

  private static boolean isAssignee(Actor actor, Task task) {
    return task.assigneeId().filter(actor::is).isPresent();
  }
}
