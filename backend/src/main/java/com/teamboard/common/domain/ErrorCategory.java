package com.teamboard.common.domain;

/**
 * Transport-agnostic classification of a domain failure.
 *
 * <p>The domain layer must not know about HTTP, so it reports <em>what kind</em> of failure
 * occurred and the API layer maps each category to a status code in exactly one place.
 */
public enum ErrorCategory {
  /** The request is syntactically fine but violates a business rule. */
  INVALID_REQUEST,
  /** The caller is not authenticated, or the credentials are wrong. */
  UNAUTHENTICATED,
  /** The caller is authenticated but not allowed to do this. */
  FORBIDDEN,
  /** The resource does not exist <em>or is not visible to the caller</em> (tenant isolation). */
  NOT_FOUND,
  /** The request conflicts with current state (duplicate, stale version). */
  CONFLICT,
  /** The caller has exceeded a rate limit or is temporarily locked out. */
  TOO_MANY_REQUESTS
}
