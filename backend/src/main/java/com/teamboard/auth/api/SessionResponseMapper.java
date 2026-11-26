package com.teamboard.auth.api;

import com.teamboard.auth.application.SessionView;
import org.mapstruct.Mapper;

/** Maps session read models to API responses. */
@Mapper
public interface SessionResponseMapper {

  SessionResponse toResponse(SessionView session);
}
