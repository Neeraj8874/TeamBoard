package com.teamboard.comment.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A comment on a task. Comments are immutable once written (there is no edit permission).
 *
 * @param id identifier
 * @param orgId owning tenant
 * @param taskId task (same org, enforced by a composite foreign key)
 * @param authorId author
 * @param body text
 * @param createdAt creation time
 */
public record Comment(
    UUID id, UUID orgId, UUID taskId, UUID authorId, String body, Instant createdAt) {}
