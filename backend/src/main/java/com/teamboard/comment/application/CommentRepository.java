package com.teamboard.comment.application;

import com.teamboard.comment.domain.Comment;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Tenant-scoped persistence port; there is deliberately no {@code findById}. */
public interface CommentRepository {

  void add(Comment comment);

  Optional<Comment> findByIdAndOrgId(UUID commentId, UUID orgId);

  Page<Comment> findByTask(UUID orgId, UUID taskId, Pageable pageable);

  void deleteByIdAndOrgId(UUID commentId, UUID orgId);
}
