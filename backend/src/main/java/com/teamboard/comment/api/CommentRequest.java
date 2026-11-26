package com.teamboard.comment.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param body comment text; the author is the caller, never a body field
 */
public record CommentRequest(@NotBlank @Size(max = 5000) String body) {}
