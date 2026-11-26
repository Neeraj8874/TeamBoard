package com.teamboard.task.application;

import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Tenant-scoped persistence port; there is deliberately no {@code findById}. */
public interface TaskRepository {

  void add(Task task);

  /**
   * Writes {@code task} if the stored version is still {@code task.version()}.
   *
   * @throws TaskVersionConflictException otherwise
   */
  void update(Task task);

  Optional<Task> findByIdAndOrgId(UUID taskId, UUID orgId);

  /** Tasks of a project, optionally filtered by status. */
  Page<Task> findByProject(
      UUID orgId, UUID projectId, Optional<TaskStatus> status, Pageable pageable);

  void deleteByIdAndOrgId(UUID taskId, UUID orgId);
}
