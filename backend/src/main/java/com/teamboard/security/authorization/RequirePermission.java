package com.teamboard.security.authorization;

import com.teamboard.membership.domain.Permission;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Requires the caller to be a member of the {@code orgId} in the path and to hold at least one of
 * the listed permissions there.
 *
 * <p>The annotated method must have a {@code UUID orgId} parameter (ArchUnit-enforced). Membership
 * is resolved from the database per request (cached in Redis, evicted on change), never from the
 * token. A non-member gets 404 (the org is invisible to them, ADR-0012); a member without the
 * permission gets 403. Listing several permissions means "any of": the {@code *_OWN} variants are
 * then narrowed by a policy in the service.
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequirePermission {

  /** Any one of these permissions suffices. */
  Permission[] value();
}
