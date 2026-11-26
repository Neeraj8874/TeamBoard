package com.teamboard.comment.infrastructure;

import com.teamboard.common.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code comments}. */
@Entity
@Table(name = "comments")
public class CommentEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(name = "task_id", nullable = false, updatable = false)
  private UUID taskId;

  @Column(name = "author_id", nullable = false, updatable = false)
  private UUID authorId;

  @Column(nullable = false, updatable = false, length = 5000)
  private String body;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected CommentEntity() {
    // Required by JPA.
  }

  CommentEntity(UUID id, UUID orgId, UUID taskId, UUID authorId, String body, Instant createdAt) {
    super(orgId);
    this.id = id;
    this.taskId = taskId;
    this.authorId = authorId;
    this.body = body;
    this.createdAt = createdAt;
  }

  UUID getId() {
    return id;
  }

  UUID getTaskId() {
    return taskId;
  }

  UUID getAuthorId() {
    return authorId;
  }

  String getBody() {
    return body;
  }

  Instant getCreatedAt() {
    return createdAt;
  }
}
