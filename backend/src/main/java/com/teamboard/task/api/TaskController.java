package com.teamboard.task.api;

import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.RequirePermission;
import com.teamboard.task.application.TaskDeletionService;
import com.teamboard.task.application.TaskService;
import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskStatus;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tasks. The {@code orgId} path variable is read by {@code @RequirePermission}; the service then
 * works on the authorized org only.
 */
@RestController
@RequestMapping("/api/orgs/{orgId}")
public class TaskController {

  private final TaskService tasks;
  private final TaskDeletionService deletion;
  private final TaskResponseMapper mapper;

  public TaskController(
      TaskService tasks, TaskDeletionService deletion, TaskResponseMapper mapper) {
    this.tasks = tasks;
    this.deletion = deletion;
    this.mapper = mapper;
  }

  @PostMapping("/projects/{projectId}/tasks")
  @ResponseStatus(HttpStatus.CREATED)
  @RequirePermission(Permission.TASK_CREATE)
  public TaskResponse create(
      @PathVariable UUID orgId,
      @PathVariable UUID projectId,
      @Valid @RequestBody TaskRequest request) {
    TaskStatus status = request.status() == null ? TaskStatus.TODO : request.status();
    return mapper.toResponse(
        tasks.create(projectId, content(request.title(), request.description(), status, request)));
  }

  @GetMapping("/projects/{projectId}/tasks")
  @RequirePermission(Permission.TASK_READ)
  public PageResponse<TaskResponse> listByProject(
      @PathVariable UUID orgId,
      @PathVariable UUID projectId,
      @RequestParam Optional<TaskStatus> status,
      @ParameterObject Pageable pageable) {
    return PageResponse.of(tasks.listByProject(projectId, status, pageable), mapper::toResponse);
  }

  @GetMapping("/tasks/{taskId}")
  @RequirePermission(Permission.TASK_READ)
  public TaskResponse get(@PathVariable UUID orgId, @PathVariable UUID taskId) {
    return mapper.toResponse(tasks.get(taskId));
  }

  /** Requires {@code task:update}, or {@code task:update-own} on one's own or assigned task. */
  @PutMapping("/tasks/{taskId}")
  @RequirePermission({Permission.TASK_UPDATE, Permission.TASK_UPDATE_OWN})
  public TaskResponse update(
      @PathVariable UUID orgId,
      @PathVariable UUID taskId,
      @Valid @RequestBody UpdateTaskRequest request) {
    Task.TaskContent content =
        new Task.TaskContent(
            request.title(),
            request.description(),
            request.status(),
            Optional.ofNullable(request.assigneeId()),
            Optional.ofNullable(request.dueDate()));
    return mapper.toResponse(tasks.update(taskId, content, request.version()));
  }

  /** Requires {@code task:delete}, or {@code task:delete-own} on a task one created. */
  @DeleteMapping("/tasks/{taskId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequirePermission({Permission.TASK_DELETE, Permission.TASK_DELETE_OWN})
  public void delete(@PathVariable UUID orgId, @PathVariable UUID taskId) {
    deletion.delete(taskId);
  }

  private static Task.TaskContent content(
      String title, String description, TaskStatus status, TaskRequest request) {
    return new Task.TaskContent(
        title,
        description,
        status,
        Optional.ofNullable(request.assigneeId()),
        Optional.ofNullable(request.dueDate()));
  }
}
