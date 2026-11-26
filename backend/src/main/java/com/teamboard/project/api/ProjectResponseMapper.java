package com.teamboard.project.api;

import com.teamboard.project.domain.Project;
import java.time.Instant;
import java.util.Optional;
import org.mapstruct.Mapper;

/** Maps projects to API responses. */
@Mapper
public interface ProjectResponseMapper {

  ProjectResponse toResponse(Project project);

  /** JSON has no Optional: an absent value is rendered as {@code null}. */
  default Instant orNull(Optional<Instant> value) {
    return value.orElse(null);
  }
}
