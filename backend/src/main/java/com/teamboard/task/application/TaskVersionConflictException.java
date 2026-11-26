package com.teamboard.task.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** The client edited a stale copy; it must reload and re-apply its change. */
public class TaskVersionConflictException extends DomainException {

  private static final long serialVersionUID = 1L;

  public TaskVersionConflictException() {
    super(
        "task-version-conflict",
        ErrorCategory.CONFLICT,
        "The task was changed by someone else. Reload it and try again.");
  }
}
