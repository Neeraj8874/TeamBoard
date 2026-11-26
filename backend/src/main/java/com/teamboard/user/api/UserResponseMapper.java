package com.teamboard.user.api;

import com.teamboard.user.application.UserProfile;
import org.mapstruct.Mapper;

/** Maps user read models to API responses. */
@Mapper
public interface UserResponseMapper {

  CurrentUserResponse toResponse(UserProfile profile);
}
