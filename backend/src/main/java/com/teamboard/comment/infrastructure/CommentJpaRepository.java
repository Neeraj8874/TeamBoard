package com.teamboard.comment.infrastructure;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code comments}. Every method is org-scoped; no {@code findById}. */
interface CommentJpaRepository extends Repository<CommentEntity, UUID> {

  Optional<CommentEntity> findByIdAndOrgId(UUID id, UUID orgId);

  Page<CommentEntity> findByOrgIdAndTaskId(UUID orgId, UUID taskId, Pageable pageable);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from CommentEntity c where c.id = :id and c.orgId = :orgId")
  int deleteByIdAndOrgId(UUID id, UUID orgId);
}
