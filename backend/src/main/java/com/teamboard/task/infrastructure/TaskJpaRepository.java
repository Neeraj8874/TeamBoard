package com.teamboard.task.infrastructure;

import com.teamboard.task.domain.TaskStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code tasks}. Every method is org-scoped; no {@code findById}. */
interface TaskJpaRepository extends Repository<TaskEntity, UUID> {

  Optional<TaskEntity> findByIdAndOrgId(UUID id, UUID orgId);

  Page<TaskEntity> findByOrgIdAndProjectId(UUID orgId, UUID projectId, Pageable pageable);

  Page<TaskEntity> findByOrgIdAndProjectIdAndStatus(
      UUID orgId, UUID projectId, TaskStatus status, Pageable pageable);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from TaskEntity t where t.id = :id and t.orgId = :orgId")
  int deleteByIdAndOrgId(UUID id, UUID orgId);
}
