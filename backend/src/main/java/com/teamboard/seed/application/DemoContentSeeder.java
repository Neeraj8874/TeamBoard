package com.teamboard.seed.application;

import com.teamboard.comment.application.CommentRepository;
import com.teamboard.comment.domain.Comment;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.common.tenant.TenantContext;
import com.teamboard.project.application.ProjectRepository;
import com.teamboard.project.domain.Project;
import com.teamboard.task.application.TaskRepository;
import com.teamboard.task.domain.Task;
import com.teamboard.task.domain.TaskStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.support.TransactionOperations;

/**
 * A small, realistic board per org: two projects, tasks in every column (one owned by the member,
 * so "own" rules can be tried), and a comment.
 */
public class DemoContentSeeder {

  private final ProjectRepository projects;
  private final TaskRepository tasks;
  private final CommentRepository comments;
  private final TransactionOperations transactions;
  private final IdGenerator ids;
  private final Clock clock;

  public DemoContentSeeder(
      ProjectRepository projects,
      TaskRepository tasks,
      CommentRepository comments,
      TransactionOperations transactions,
      IdGenerator ids,
      Clock clock) {
    this.projects = projects;
    this.tasks = tasks;
    this.comments = comments;
    this.transactions = transactions;
    this.ids = ids;
    this.clock = clock;
  }

  /** Seeds {@code orgId}'s content, authored by its owner and member. */
  public void createContent(UUID orgId, UUID ownerId, UUID memberId) {
    TenantContext.callAs(
        orgId,
        () -> {
          transactions.executeWithoutResult(status -> seed(orgId, ownerId, memberId));
          return orgId;
        });
  }

  private void seed(UUID orgId, UUID ownerId, UUID memberId) {
    Instant now = clock.instant();
    Project launch =
        Project.create(ids.newId(), orgId, "Website launch", "Ship the new site", ownerId, now);
    Project ops = Project.create(ids.newId(), orgId, "Operations", "Day-to-day work", ownerId, now);
    projects.add(launch);
    projects.add(ops);
    Task design = task(launch, "Design the landing page", TaskStatus.DONE, ownerId, memberId);
    task(launch, "Write the launch announcement", TaskStatus.IN_PROGRESS, memberId, memberId);
    task(launch, "Set up analytics", TaskStatus.TODO, ownerId, null);
    task(ops, "Rotate the on-call schedule", TaskStatus.TODO, ownerId, memberId);
    comments.add(
        new Comment(ids.newId(), orgId, design.id(), memberId, "Approved by marketing.", now));
  }

  private Task task(Project project, String title, TaskStatus status, UUID creator, UUID assignee) {
    Task.TaskContent content =
        new Task.TaskContent(
            title,
            "",
            status,
            Optional.ofNullable(assignee),
            Optional.of(LocalDate.now(clock).plusWeeks(2)));
    Task task =
        Task.create(ids.newId(), project.orgId(), project.id(), content, creator, clock.instant());
    tasks.add(task);
    return task;
  }
}
