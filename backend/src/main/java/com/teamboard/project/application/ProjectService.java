package com.teamboard.project.application;

import com.teamboard.common.id.IdGenerator;
import com.teamboard.project.domain.Project;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Project use cases. Callers have passed {@code @RequirePermission} for the org. */
@Service
public class ProjectService {

  private final ProjectRepository projects;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public ProjectService(
      ProjectRepository projects, IdGenerator ids, Clock clock, ApplicationEventPublisher events) {
    this.projects = projects;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
  }

  @Transactional
  public Project create(UUID orgId, UUID userId, ProjectCommand command) {
    Project project =
        Project.create(
            ids.newId(), orgId, command.name(), command.description(), userId, clock.instant());
    projects.add(project);
    return project;
  }

  @Transactional(readOnly = true)
  public Project get(UUID orgId, UUID projectId) {
    return projects.findByIdAndOrgId(projectId, orgId).orElseThrow(ProjectNotFoundException::new);
  }

  @Transactional(readOnly = true)
  public Page<Project> list(UUID orgId, Pageable pageable) {
    return projects.findAllByOrgId(orgId, pageable);
  }

  @Transactional
  public Project update(UUID orgId, UUID projectId, ProjectCommand command) {
    Project updated =
        get(orgId, projectId)
            .edit(command.name(), command.description(), command.archived(), clock.instant());
    projects.update(updated);
    return updated;
  }

  @Transactional
  public void delete(UUID orgId, UUID projectId) {
    get(orgId, projectId);
    projects.deleteByIdAndOrgId(projectId, orgId);
    events.publishEvent(new ProjectDeletedEvent(orgId, projectId));
  }
}
