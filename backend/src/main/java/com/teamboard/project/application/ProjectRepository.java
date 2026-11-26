package com.teamboard.project.application;

import com.teamboard.project.domain.Project;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Tenant-scoped persistence port. Every lookup takes the org id: there is deliberately no {@code
 * findById} (ArchUnit-enforced), so a service cannot load another tenant's project by id.
 */
public interface ProjectRepository {

  void add(Project project);

  void update(Project project);

  Optional<Project> findByIdAndOrgId(UUID projectId, UUID orgId);

  Page<Project> findAllByOrgId(UUID orgId, Pageable pageable);

  /** Deletes the project and, by cascade, its tasks and comments. */
  void deleteByIdAndOrgId(UUID projectId, UUID orgId);
}
