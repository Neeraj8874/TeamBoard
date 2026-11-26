package com.teamboard.task.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.comment.domain.Comment;
import com.teamboard.comment.domain.CommentPolicy;
import com.teamboard.membership.domain.Actor;
import com.teamboard.membership.domain.Role;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TaskPolicyTest {

  private final UUID org = UUID.randomUUID();
  private final UUID creator = UUID.randomUUID();
  private final UUID assignee = UUID.randomUUID();
  private final Task task =
      Task.create(
          UUID.randomUUID(),
          org,
          UUID.randomUUID(),
          new Task.TaskContent("t", "", TaskStatus.TODO, Optional.of(assignee), Optional.empty()),
          creator,
          Instant.now());

  @Test
  void shouldLetAdminsUpdateAndDeleteAnyTask() {
    Actor admin = new Actor(org, UUID.randomUUID(), Role.ADMIN);

    assertThat(TaskPolicy.canUpdate(admin, task)).isTrue();
    assertThat(TaskPolicy.canDelete(admin, task)).isTrue();
  }

  @Test
  void shouldLetMembersUpdateTasksTheyCreatedOrAreAssigned() {
    assertThat(TaskPolicy.canUpdate(new Actor(org, creator, Role.MEMBER), task)).isTrue();
    assertThat(TaskPolicy.canUpdate(new Actor(org, assignee, Role.MEMBER), task)).isTrue();
    assertThat(TaskPolicy.canUpdate(new Actor(org, UUID.randomUUID(), Role.MEMBER), task))
        .isFalse();
  }

  @Test
  void shouldLetMembersDeleteOnlyTasksTheyCreated() {
    assertThat(TaskPolicy.canDelete(new Actor(org, creator, Role.MEMBER), task)).isTrue();
    assertThat(TaskPolicy.canDelete(new Actor(org, assignee, Role.MEMBER), task)).isFalse();
  }

  @Test
  void shouldNeverLetViewersChangeTasks_evenTheirOwn() {
    Actor viewer = new Actor(org, creator, Role.VIEWER);

    assertThat(TaskPolicy.canUpdate(viewer, task)).isFalse();
    assertThat(TaskPolicy.canDelete(viewer, task)).isFalse();
  }

  @Test
  void shouldLetMembersDeleteOnlyTheirOwnComments() {
    UUID author = UUID.randomUUID();
    Comment comment = new Comment(UUID.randomUUID(), org, task.id(), author, "b", Instant.now());

    assertThat(CommentPolicy.canDelete(new Actor(org, author, Role.MEMBER), comment)).isTrue();
    assertThat(CommentPolicy.canDelete(new Actor(org, creator, Role.MEMBER), comment)).isFalse();
    assertThat(CommentPolicy.canDelete(new Actor(org, creator, Role.ADMIN), comment)).isTrue();
    assertThat(CommentPolicy.canDelete(new Actor(org, author, Role.VIEWER), comment)).isFalse();
  }
}
