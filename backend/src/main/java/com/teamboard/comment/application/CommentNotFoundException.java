package com.teamboard.comment.application;

import com.teamboard.common.domain.DomainException;
import com.teamboard.common.domain.ErrorCategory;

/** No such comment in the caller's org (comments of other orgs look exactly the same). */
public class CommentNotFoundException extends DomainException {

  private static final long serialVersionUID = 1L;

  public CommentNotFoundException() {
    super("comment-not-found", ErrorCategory.NOT_FOUND, "The comment was not found.");
  }
}
