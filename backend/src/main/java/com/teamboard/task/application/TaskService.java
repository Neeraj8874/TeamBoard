package com.teamboard.task.application;

import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.application.MembershipLookup;
import com.teamboard.membership.domain.Actor;
import com.teamboard.project.application.ProjectService;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskPolicy;
import com.teamboard.task.domain.TaskStatus;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Task use cases. The permission check ran before the controller; this service applies the
 * ownership policy ({@link TaskPolicy}) to the loaded task, and every lookup is org-scoped.
 */
@Service
public class TaskService {

  private final TaskRepository tasks;
  private final ProjectService projects;
  private final MembershipLookup memberships;
  private final CurrentActor currentActor;
  private final IdGenerator ids;
  private final Clock clock;

  public TaskService(
      TaskRepository tasks,
      ProjectService projects,
      MembershipLookup memberships,
      CurrentActor currentActor,
      IdGenerator ids,
      Clock clock) {
    this.tasks = tasks;
    this.projects = projects;
    this.memberships = memberships;
    this.currentActor = currentActor;
    this.ids = ids;
    this.clock = clock;
  }

  @Transactional
  public Task create(UUID projectId, Task.TaskContent content) {
    Actor actor = currentActor.require();
    projects.get(actor.orgId(), projectId);
    requireAssigneeIsMember(actor, content);
    Task task =
        Task.create(
            ids.newId(), actor.orgId(), projectId, content, actor.userId(), clock.instant());
    tasks.add(task);
    return task;
  }

  @Transactional(readOnly = true)
  public Task get(UUID taskId) {
    return find(currentActor.require(), taskId);
  }

  @Transactional(readOnly = true)
  public Page<Task> listByProject(UUID projectId, Optional<TaskStatus> status, Pageable pageable) {
    Actor actor = currentActor.require();
    projects.get(actor.orgId(), projectId);
    return tasks.findByProject(actor.orgId(), projectId, status, pageable);
  }

  /**
   * Replaces the editable fields.
   *
   * @param expectedVersion the version the client edited; a mismatch is a 409
   */
  @Transactional
  public Task update(UUID taskId, Task.TaskContent content, long expectedVersion) {
    Actor actor = currentActor.require();
    Task task = find(actor, taskId);
    if (!TaskPolicy.canUpdate(actor, task)) {
      throw new AccessDeniedException("Not allowed to update this task");
    }
    if (task.version() != expectedVersion) {
      throw new TaskVersionConflictException();
    }
    requireAssigneeIsMember(actor, content);
    Task updated = task.withContent(content);
    tasks.update(updated);
    return find(actor, taskId);
  }

  private Task find(Actor actor, UUID taskId) {
    return tasks.findByIdAndOrgId(taskId, actor.orgId()).orElseThrow(TaskNotFoundException::new);
  }

  private void requireAssigneeIsMember(Actor actor, Task.TaskContent content) {
    content
        .assigneeId()
        .filter(assignee -> !memberships.isMember(actor.orgId(), assignee))
        .ifPresent(outsider -> {
          throw new InvalidAssigneeException();
        });
  }
}
