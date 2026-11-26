package com.teamboard.task.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * A task on a project board.
 *
 * @param id identifier
 * @param orgId owning tenant
 * @param projectId project (same org, enforced by a composite foreign key)
 * @param content the editable fields
 * @param createdBy creator
 * @param createdAt creation time
 * @param version optimistic-lock version; clients send it back with updates
 */
public record Task(
    UUID id,
    UUID orgId,
    UUID projectId,
    TaskContent content,
    UUID createdBy,
    Instant createdAt,
    long version) {

  public static Task create(
      UUID id, UUID orgId, UUID projectId, TaskContent content, UUID createdBy, Instant now) {
    return new Task(id, orgId, projectId, content, createdBy, now, 0);
  }

  public Task withContent(TaskContent newContent) {
    return new Task(id, orgId, projectId, newContent, createdBy, createdAt, version);
  }

  public Optional<UUID> assigneeId() {
    return content.assigneeId();
  }

  /**
   * The editable fields of a task.
   *
   * @param title title
   * @param description description (may be empty)
   * @param status board column
   * @param assigneeId assigned member, if any
   * @param dueDate due date, if any
   */
  public record TaskContent(
      String title,
      String description,
      TaskStatus status,
      Optional<UUID> assigneeId,
      Optional<LocalDate> dueDate) {}
}
