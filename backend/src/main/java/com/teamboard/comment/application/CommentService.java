package com.teamboard.comment.application;

import com.teamboard.comment.domain.Comment;
import com.teamboard.comment.domain.CommentPolicy;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.domain.Actor;
import com.teamboard.security.authorization.CurrentActor;
import com.teamboard.task.application.TaskService;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Comment use cases; the task must exist in the caller's org. */
@Service
public class CommentService {

  private final CommentRepository comments;
  private final TaskService tasks;
  private final CurrentActor currentActor;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public CommentService(
      CommentRepository comments,
      TaskService tasks,
      CurrentActor currentActor,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events) {
    this.comments = comments;
    this.tasks = tasks;
    this.currentActor = currentActor;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
  }

  @Transactional
  public Comment add(UUID taskId, String body) {
    Actor actor = currentActor.require();
    tasks.get(taskId);
    Comment comment =
        new Comment(ids.newId(), actor.orgId(), taskId, actor.userId(), body, clock.instant());
    comments.add(comment);
    return comment;
  }

  @Transactional(readOnly = true)
  public Page<Comment> listByTask(UUID taskId, Pageable pageable) {
    Actor actor = currentActor.require();
    tasks.get(taskId);
    return comments.findByTask(actor.orgId(), taskId, pageable);
  }

  @Transactional
  public void delete(UUID commentId) {
    Actor actor = currentActor.require();
    Comment comment =
        comments
            .findByIdAndOrgId(commentId, actor.orgId())
            .orElseThrow(CommentNotFoundException::new);
    if (!CommentPolicy.canDelete(actor, comment)) {
      throw new AccessDeniedException("Not allowed to delete this comment");
    }
    comments.deleteByIdAndOrgId(commentId, actor.orgId());
    events.publishEvent(new CommentDeletedEvent(actor.orgId(), commentId));
  }
}
