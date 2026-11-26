package com.teamboard.comment.api;

import com.teamboard.comment.application.CommentService;
import com.teamboard.common.api.PageResponse;
import com.teamboard.membership.domain.Permission;
import com.teamboard.security.authorization.RequirePermission;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Comments on tasks. Reading comments needs the same permission as reading the task. */
@RestController
@RequestMapping("/api/orgs/{orgId}")
public class CommentController {

  private final CommentService comments;
  private final CommentResponseMapper mapper;

  public CommentController(CommentService comments, CommentResponseMapper mapper) {
    this.comments = comments;
    this.mapper = mapper;
  }

  @PostMapping("/tasks/{taskId}/comments")
  @ResponseStatus(HttpStatus.CREATED)
  @RequirePermission(Permission.COMMENT_CREATE)
  public CommentResponse add(
      @PathVariable UUID orgId,
      @PathVariable UUID taskId,
      @Valid @RequestBody CommentRequest request) {
    return mapper.toResponse(comments.add(taskId, request.body()));
  }

  @GetMapping("/tasks/{taskId}/comments")
  @RequirePermission(Permission.TASK_READ)
  public PageResponse<CommentResponse> listByTask(
      @PathVariable UUID orgId, @PathVariable UUID taskId, @ParameterObject Pageable pageable) {
    return PageResponse.of(comments.listByTask(taskId, pageable), mapper::toResponse);
  }

  /** {@code comment:delete-any}, or {@code comment:delete-own} for one's own comment. */
  @DeleteMapping("/comments/{commentId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequirePermission({Permission.COMMENT_DELETE_ANY, Permission.COMMENT_DELETE_OWN})
  public void delete(@PathVariable UUID orgId, @PathVariable UUID commentId) {
    comments.delete(commentId);
  }
}
