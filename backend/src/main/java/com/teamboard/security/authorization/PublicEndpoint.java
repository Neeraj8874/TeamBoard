package com.teamboard.security.authorization;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares that an endpoint is intentionally reachable without authentication.
 *
 * <p>This is the explicit "I thought about it" marker the ArchUnit rule requires on controller
 * methods that carry no {@code @PreAuthorize} or {@code @RequirePermission}. It does not open the
 * endpoint by itself: the URL must also be {@code permitAll()} in its filter chain, which is
 * deny-by-default.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicEndpoint {

  /** Why this endpoint must be public; for reviewers. */
  String value();
}
