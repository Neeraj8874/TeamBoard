package com.teamboard.comment.api;

import java.time.Instant;
import java.util.UUID;

/**
 * @param id comment id
 * @param taskId task id
 * @param authorId author's user id
 * @param body text
 * @param createdAt creation time
 */
public record CommentResponse(
    UUID id, UUID taskId, UUID authorId, String body, Instant createdAt) {}
