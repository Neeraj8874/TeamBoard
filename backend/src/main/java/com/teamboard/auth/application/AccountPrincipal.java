package com.teamboard.auth.application;

import java.util.UUID;

/**
 * What a successful password authentication yields: the account it proved. Implemented by the
 * infrastructure's {@code UserDetails} so the application layer never depends on that adapter.
 */
public interface AccountPrincipal {

  /** The authenticated user's id. */
  UUID userId();
}
