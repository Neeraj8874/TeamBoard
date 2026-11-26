package com.teamboard.security.authorization;

import com.teamboard.membership.domain.Actor;
import java.util.Optional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * The {@link Actor} of the current org-scoped request, bound by {@link
 * PermissionAuthorizationManager} once the permission check has passed. Application services read
 * it for ownership policies.
 */
@Component
public class CurrentActor {

  private static final ThreadLocal<Actor> ACTOR = new ThreadLocal<>();

  /**
   * The current actor.
   *
   * @throws AccessDeniedException if no permission check ran for this request (fail closed: a
   *     service reached without {@code @RequirePermission} must not proceed)
   */
  public Actor require() {
    return Optional.ofNullable(ACTOR.get())
        .orElseThrow(() -> new AccessDeniedException("No authorized org context"));
  }

  static void set(Actor actor) {
    ACTOR.set(actor);
  }

  static void clear() {
    ACTOR.remove();
  }
}
