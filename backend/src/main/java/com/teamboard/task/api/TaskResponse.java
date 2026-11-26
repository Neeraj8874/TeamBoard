package com.teamboard.task.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.lang.Nullable;

/**
 * @param id task id
 * @param projectId project id
 * @param title title
 * @param description description
 * @param status column
 * @param assigneeId assignee or null
 * @param dueDate due date or null
 * @param createdBy creator
 * @param createdAt creation time
 * @param version optimistic-lock version to send back on update
 */
public record TaskResponse(
    UUID id,
    UUID projectId,
    String title,
    String description,
    String status,
    @Nullable UUID assigneeId,
    @Nullable LocalDate dueDate,
    UUID createdBy,
    Instant createdAt,
    long version) {}
