package com.teamboard.project.infrastructure;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code projects}. Every method is org-scoped; no {@code findById}. */
interface ProjectJpaRepository extends Repository<ProjectEntity, UUID> {

  Optional<ProjectEntity> findByIdAndOrgId(UUID id, UUID orgId);

  Page<ProjectEntity> findAllByOrgId(UUID orgId, Pageable pageable);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from ProjectEntity p where p.id = :id and p.orgId = :orgId")
  int deleteByIdAndOrgId(UUID id, UUID orgId);
}
