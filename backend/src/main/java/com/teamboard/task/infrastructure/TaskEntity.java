package com.teamboard.task.infrastructure;

import com.teamboard.common.persistence.TenantScopedEntity;
import com.teamboard.task.domain.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * JPA mapping of {@code tasks}; {@code @Version} makes concurrent edits fail instead of merging.
 */
@Entity
@Table(name = "tasks")
public class TaskEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(name = "project_id", nullable = false, updatable = false)
  private UUID projectId;

  @Column(nullable = false, length = 200)
  private String title;

  @Column(nullable = false, length = 10_000)
  private String description;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private TaskStatus status;

  @Column(name = "assignee_id")
  private UUID assigneeId;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "created_by", nullable = false, updatable = false)
  private UUID createdBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version private long version;

  protected TaskEntity() {
    // Required by JPA.
  }

  TaskEntity(UUID id, UUID orgId, UUID projectId, UUID createdBy, Instant createdAt) {
    super(orgId);
    this.id = id;
    this.projectId = projectId;
    this.createdBy = createdBy;
    this.createdAt = createdAt;
  }

  UUID getId() {
    return id;
  }

  UUID getProjectId() {
    return projectId;
  }

  String getTitle() {
    return title;
  }

  String getDescription() {
    return description;
  }

  TaskStatus getStatus() {
    return status;
  }

  UUID getAssigneeId() {
    return assigneeId;
  }

  LocalDate getDueDate() {
    return dueDate;
  }

  UUID getCreatedBy() {
    return createdBy;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  long getVersion() {
    return version;
  }

  void update(Contents contents, Instant at) {
    this.title = contents.title();
    this.description = contents.description();
    this.status = contents.status();
    this.assigneeId = contents.assigneeId();
    this.dueDate = contents.dueDate();
    this.updatedAt = at;
  }

  /**
   * Editable columns.
   *
   * @param title title
   * @param description description
   * @param status status
   * @param assigneeId assignee or null
   * @param dueDate due date or null
   */
  record Contents(
      String title, String description, TaskStatus status, UUID assigneeId, LocalDate dueDate) {}
}
