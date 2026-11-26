package com.teamboard.task.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** Tasks can only be assigned to members of the same organization. */
public class InvalidAssigneeException extends DomainException {

  private static final long serialVersionUID = 1L;

  public InvalidAssigneeException() {
    super(
        "invalid-assignee",
        ErrorCategory.INVALID_REQUEST,
        "The assignee must be a member of this organization.");
  }
}
