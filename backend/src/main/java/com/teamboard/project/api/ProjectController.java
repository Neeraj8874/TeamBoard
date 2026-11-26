package com.teamboard.project.api;

import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.project.application.ProjectCommand;
import com.teamboard.project.application.ProjectService;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.security.authorization.RequirePermission;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Projects of one organization. */
@RestController
@RequestMapping("/api/orgs/{orgId}/projects")
public class ProjectController {

  private final ProjectService projects;
  private final ProjectResponseMapper mapper;
  private final CurrentActor currentActor;

  public ProjectController(
      ProjectService projects, ProjectResponseMapper mapper, CurrentActor currentActor) {
    this.projects = projects;
    this.mapper = mapper;
    this.currentActor = currentActor;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RequirePermission(Permission.PROJECT_CREATE)
  public ProjectResponse create(
      @PathVariable UUID orgId, @Valid @RequestBody ProjectRequest request) {
    return mapper.toResponse(
        projects.create(orgId, currentActor.require().userId(), command(request)));
  }

  @GetMapping
  @RequirePermission(Permission.PROJECT_READ)
  public PageResponse<ProjectResponse> list(
      @PathVariable UUID orgId, @ParameterObject Pageable pageable) {
    return PageResponse.of(projects.list(orgId, pageable), mapper::toResponse);
  }

  @GetMapping("/{projectId}")
  @RequirePermission(Permission.PROJECT_READ)
  public ProjectResponse get(@PathVariable UUID orgId, @PathVariable UUID projectId) {
    return mapper.toResponse(projects.get(orgId, projectId));
  }

  @PatchMapping("/{projectId}")
  @RequirePermission(Permission.PROJECT_UPDATE)
  public ProjectResponse update(
      @PathVariable UUID orgId,
      @PathVariable UUID projectId,
      @Valid @RequestBody ProjectRequest request) {
    return mapper.toResponse(projects.update(orgId, projectId, command(request)));
  }

  @DeleteMapping("/{projectId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequirePermission(Permission.PROJECT_DELETE)
  public void delete(@PathVariable UUID orgId, @PathVariable UUID projectId) {
    projects.delete(orgId, projectId);
  }

  private static ProjectCommand command(ProjectRequest request) {
    return new ProjectCommand(request.name(), request.description(), request.archived());
  }
}
