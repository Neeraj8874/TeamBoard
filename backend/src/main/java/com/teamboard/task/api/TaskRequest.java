package com.teamboard.task.api;

import com.teamboard.task.domain.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Create a task. No {@code orgId}, {@code projectId} or {@code createdBy}: path and caller decide.
 *
 * @param title title
 * @param description description (may be empty)
 * @param status initial column; the first column when omitted
 * @param assigneeId assignee (must be a member), or null
 * @param dueDate due date, or null
 */
public record TaskRequest(
    @NotBlank @Size(max = 200) String title,
    @NotNull @Size(max = 10_000) String description,
    TaskStatus status,
    UUID assigneeId,
    LocalDate dueDate) {}
