package com.teamboard.task.api;

import com.teamboard.task.domain.Task;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps tasks to API responses. */
@Mapper
public interface TaskResponseMapper {

  @Mapping(target = "title", source = "content.title")
  @Mapping(target = "description", source = "content.description")
  @Mapping(target = "status", source = "content.status")
  // JSON has no Optional: absent values are rendered as null.
  @Mapping(target = "assigneeId", expression = "java(task.content().assigneeId().orElse(null))")
  @Mapping(target = "dueDate", expression = "java(task.content().dueDate().orElse(null))")
  TaskResponse toResponse(Task task);
}
