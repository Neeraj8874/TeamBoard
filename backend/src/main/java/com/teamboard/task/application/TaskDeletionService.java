package com.teamboard.task.application;

import com.teamboard.membership.domain.Actor;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskPolicy;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Deletes a task after the ownership policy ({@link TaskPolicy}) allowed it; audited. */
@Service
public class TaskDeletionService {

  private final TaskRepository tasks;
  private final CurrentActor currentActor;
  private final ApplicationEventPublisher events;

  public TaskDeletionService(
      TaskRepository tasks, CurrentActor currentActor, ApplicationEventPublisher events) {
    this.tasks = tasks;
    this.currentActor = currentActor;
    this.events = events;
  }

  @Transactional
  public void delete(UUID taskId) {
    Actor actor = currentActor.require();
    Task task =
        tasks.findByIdAndOrgId(taskId, actor.orgId()).orElseThrow(TaskNotFoundException::new);
    if (!TaskPolicy.canDelete(actor, task)) {
      throw new AccessDeniedException("Not allowed to delete this task");
    }
    tasks.deleteByIdAndOrgId(taskId, actor.orgId());
    events.publishEvent(new TaskDeletedEvent(actor.orgId(), taskId));
  }
}
