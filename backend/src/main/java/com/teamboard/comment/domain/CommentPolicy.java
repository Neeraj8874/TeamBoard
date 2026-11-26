package com.teamboard.comment.domain;

import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Permission;

/**
 * Ownership rule for comments: {@code comment:delete-any} deletes any comment, {@code
 * comment:delete-own} only the caller's own.
 */
public final class CommentPolicy {

  private CommentPolicy() {}

  public static boolean canDelete(Actor actor, Comment comment) {
    return actor.has(Permission.COMMENT_DELETE_ANY)
        || actor.has(Permission.COMMENT_DELETE_OWN) && actor.is(comment.authorId());
  }
}
