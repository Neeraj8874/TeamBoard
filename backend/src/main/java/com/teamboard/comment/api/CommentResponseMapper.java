package com.teamboard.comment.api;

import com.teamboard.comment.domain.Comment;
import org.mapstruct.Mapper;

/** Maps comments to API responses. */
@Mapper
public interface CommentResponseMapper {

  CommentResponse toResponse(Comment comment);
}
