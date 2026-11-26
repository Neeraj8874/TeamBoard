package com.teamboard.task.api;

import com.teamboard.task.domain.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Full replacement of a task's editable fields, guarded by optimistic locking.
 *
 * @param title title
 * @param description description
 * @param status column
 * @param assigneeId assignee or null (unassigned)
 * @param dueDate due date or null
 * @param version the version the client read; a stale value answers 409
 */
public record UpdateTaskRequest(
    @NotBlank @Size(max = 200) String title,
    @NotNull @Size(max = 10_000) String description,
    @NotNull TaskStatus status,
    UUID assigneeId,
    LocalDate dueDate,
    @NotNull @PositiveOrZero Long version) {}
