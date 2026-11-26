package com.teamboard.project.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such project in the caller's org (projects of other orgs look exactly the same). */
public class ProjectNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public ProjectNotFoundException() {
    super("project-not-found", ErrorCategory.NOT_FOUND, "The project was not found.");
  }
}
