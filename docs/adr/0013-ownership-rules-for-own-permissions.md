# ADR-0013: What "own" means for the *_OWN permissions

- Status: Accepted
- Date: 2026-11-25

## Context
The spec gives MEMBERs `TASK_UPDATE_OWN`, `TASK_DELETE_OWN` and `COMMENT_DELETE_OWN` but does
not define "own" for tasks, which have both a creator and an assignee.

## Decision
- **Update own task:** the caller created the task **or** is its assignee. Working on a task
  means moving it across the board, so assignees must be able to change its status.
- **Delete own task:** only the creator. Deletion destroys others' work (comments), and being
  assigned a task should not grant the power to remove it. This is the more restrictive
  choice where the spec is silent.
- **Delete own comment:** the author.
- Policies (`TaskPolicy`, `CommentPolicy`) are pure functions of the `Actor` (resolved from
  the database) and the loaded resource. Services call them after the org-scoped lookup.
- Comments cannot be edited; the catalogue has no comment-update permission.

## Consequences
- An assignee can reassign a task away from themselves and thereby lose edit rights. That is
  acceptable: ADMINs can always fix it.
