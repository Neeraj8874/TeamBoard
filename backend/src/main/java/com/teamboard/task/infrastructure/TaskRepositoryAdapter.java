package com.teamboard.task.infrastructure;

import com.teamboard.task.application.TaskNotFoundException;
import com.teamboard.task.application.TaskRepository;
import com.teamboard.task.application.TaskVersionConflictException;
import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskStatus;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link TaskRepository}. */
@Component
class TaskRepositoryAdapter implements TaskRepository {

  private static final Sort OLDEST_FIRST = Sort.by("createdAt", "id");

  private final TaskJpaRepository jpa;
  private final EntityManager entityManager;
  private final Clock clock;

  TaskRepositoryAdapter(TaskJpaRepository jpa, EntityManager entityManager, Clock clock) {
    this.jpa = jpa;
    this.entityManager = entityManager;
    this.clock = clock;
  }

  @Override
  public void add(Task task) {
    TaskEntity entity =
        new TaskEntity(
            task.id(), task.orgId(), task.projectId(), task.createdBy(), task.createdAt());
    entity.update(contents(task), task.createdAt());
    entityManager.persist(entity);
  }

  @Override
  public void update(Task task) {
    TaskEntity entity =
        jpa.findByIdAndOrgId(task.id(), task.orgId()).orElseThrow(TaskNotFoundException::new);
    if (entity.getVersion() != task.version()) {
      throw new TaskVersionConflictException();
    }
    entity.update(contents(task), clock.instant());
    entityManager.flush();
  }

  @Override
  public Optional<Task> findByIdAndOrgId(UUID taskId, UUID orgId) {
    return jpa.findByIdAndOrgId(taskId, orgId).map(TaskRepositoryAdapter::toDomain);
  }

  @Override
  public Page<Task> findByProject(
      UUID orgId, UUID projectId, Optional<TaskStatus> status, Pageable pageable) {
    Pageable sorted =
        PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), OLDEST_FIRST);
    Page<TaskEntity> page =
        status
            .map(s -> jpa.findByOrgIdAndProjectIdAndStatus(orgId, projectId, s, sorted))
            .orElseGet(() -> jpa.findByOrgIdAndProjectId(orgId, projectId, sorted));
    return page.map(TaskRepositoryAdapter::toDomain);
  }

  @Override
  public void deleteByIdAndOrgId(UUID taskId, UUID orgId) {
    jpa.deleteByIdAndOrgId(taskId, orgId);
  }

  private static TaskEntity.Contents contents(Task task) {
    Task.TaskContent content = task.content();
    return new TaskEntity.Contents(
        content.title(),
        content.description(),
        content.status(),
        content.assigneeId().orElse(null),
        content.dueDate().orElse(null));
  }

  private static Task toDomain(TaskEntity entity) {
    return new Task(
        entity.getId(),
        entity.getOrgId(),
        entity.getProjectId(),
        new Task.TaskContent(
            entity.getTitle(),
            entity.getDescription(),
            entity.getStatus(),
            Optional.ofNullable(entity.getAssigneeId()),
            Optional.ofNullable(entity.getDueDate())),
        entity.getCreatedBy(),
        entity.getCreatedAt(),
        entity.getVersion());
  }
}
