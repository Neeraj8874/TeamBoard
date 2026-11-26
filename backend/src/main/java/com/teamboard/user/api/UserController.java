package com.teamboard.user.api;

import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.RequireUser;
import com.teamboard.user.application.UserProfileService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own account. */
@RestController
@RequestMapping("/api/users")
public class UserController {

  private final UserProfileService profiles;
  private final UserResponseMapper mapper;

  public UserController(UserProfileService profiles, UserResponseMapper mapper) {
    this.profiles = profiles;
    this.mapper = mapper;
  }

  /** Any authenticated user may read their own profile; there is no way to name another user. */
  @GetMapping("/me")
  @RequireUser
  public CurrentUserResponse currentUser(@AuthenticationPrincipal AuthenticatedUser user) {
    return mapper.toResponse(profiles.profileOf(user.userId()));
  }
}
