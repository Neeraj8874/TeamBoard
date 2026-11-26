package com.teamboard.comment.infrastructure;

import com.teamboard.comment.application.CommentRepository;
import com.teamboard.comment.domain.Comment;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link CommentRepository}. */
@Component
class CommentRepositoryAdapter implements CommentRepository {

  private static final Sort OLDEST_FIRST = Sort.by("createdAt", "id");

  private final CommentJpaRepository jpa;
  private final EntityManager entityManager;

  CommentRepositoryAdapter(CommentJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public void add(Comment comment) {
    entityManager.persist(
        new CommentEntity(
            comment.id(),
            comment.orgId(),
            comment.taskId(),
            comment.authorId(),
            comment.body(),
            comment.createdAt()));
  }

  @Override
  public Optional<Comment> findByIdAndOrgId(UUID commentId, UUID orgId) {
    return jpa.findByIdAndOrgId(commentId, orgId).map(CommentRepositoryAdapter::toDomain);
  }

  @Override
  public Page<Comment> findByTask(UUID orgId, UUID taskId, Pageable pageable) {
    Pageable sorted =
        PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), OLDEST_FIRST);
    return jpa.findByOrgIdAndTaskId(orgId, taskId, sorted).map(CommentRepositoryAdapter::toDomain);
  }

  @Override
  public void deleteByIdAndOrgId(UUID commentId, UUID orgId) {
    jpa.deleteByIdAndOrgId(commentId, orgId);
  }

  private static Comment toDomain(CommentEntity entity) {
    return new Comment(
        entity.getId(),
        entity.getOrgId(),
        entity.getTaskId(),
        entity.getAuthorId(),
        entity.getBody(),
        entity.getCreatedAt());
  }
}
