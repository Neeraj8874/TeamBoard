package com.teamboard.task.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such task in the caller's org (tasks of other orgs look exactly the same). */
public class TaskNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public TaskNotFoundException() {
    super("task-not-found", ErrorCategory.NOT_FOUND, "The task was not found.");
  }
}
