package com.teamboard.project.infrastructure;

import com.teamboard.project.application.ProjectNotFoundException;
import com.teamboard.project.application.ProjectRepository;
import com.teamboard.project.domain.Project;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link ProjectRepository}. */
@Component
class ProjectRepositoryAdapter implements ProjectRepository {

  private static final Sort BY_NAME = Sort.by("name", "id");

  private final ProjectJpaRepository jpa;
  private final EntityManager entityManager;
  private final Clock clock;

  ProjectRepositoryAdapter(ProjectJpaRepository jpa, EntityManager entityManager, Clock clock) {
    this.jpa = jpa;
    this.entityManager = entityManager;
    this.clock = clock;
  }

  @Override
  public void add(Project project) {
    ProjectEntity entity =
        new ProjectEntity(project.id(), project.orgId(), project.createdBy(), project.createdAt());
    copy(project, entity);
    entityManager.persist(entity);
  }

  @Override
  public void update(Project project) {
    copy(
        project,
        jpa.findByIdAndOrgId(project.id(), project.orgId())
            .orElseThrow(ProjectNotFoundException::new));
  }

  @Override
  public Optional<Project> findByIdAndOrgId(UUID projectId, UUID orgId) {
    return jpa.findByIdAndOrgId(projectId, orgId).map(ProjectRepositoryAdapter::toDomain);
  }

  @Override
  public Page<Project> findAllByOrgId(UUID orgId, Pageable pageable) {
    Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), BY_NAME);
    return jpa.findAllByOrgId(orgId, sorted).map(ProjectRepositoryAdapter::toDomain);
  }

  @Override
  public void deleteByIdAndOrgId(UUID projectId, UUID orgId) {
    jpa.deleteByIdAndOrgId(projectId, orgId);
  }

  private void copy(Project project, ProjectEntity entity) {
    entity.update(
        project.name(), project.description(), project.archivedAt().orElse(null), clock.instant());
  }

  private static Project toDomain(ProjectEntity entity) {
    return new Project(
        entity.getId(),
        entity.getOrgId(),
        entity.getName(),
        entity.getDescription(),
        entity.getCreatedBy(),
        entity.getCreatedAt(),
        Optional.ofNullable(entity.getArchivedAt()));
  }
}
