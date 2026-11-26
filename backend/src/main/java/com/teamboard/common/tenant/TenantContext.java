package com.teamboard.common.tenant;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * The organization the current request is authorized for. Set by the permission check
 * ({@code @RequirePermission}) only after it has verified the caller's membership, cleared when the
 * request ends. The data layer reads it to enable the Hibernate tenant filter and to set {@code
 * app.current_org_id} for PostgreSQL Row-Level Security.
 *
 * <p>Thread-bound: every request runs on its own (virtual) thread, and nothing here propagates to
 * {@code @Async} work, which therefore runs with no tenant and sees no tenant rows.
 */
public final class TenantContext {

  private static final ThreadLocal<UUID> CURRENT_ORG = new ThreadLocal<>();

  private TenantContext() {}

  public static Optional<UUID> currentOrgId() {
    return Optional.ofNullable(CURRENT_ORG.get());
  }

  /** Binds {@code orgId} to the current thread. */
  public static void set(UUID orgId) {
    CURRENT_ORG.set(orgId);
  }

  public static void clear() {
    CURRENT_ORG.remove();
  }

  /** Runs {@code work} with {@code orgId} bound, restoring the previous value afterwards. */
  public static <T> T callAs(UUID orgId, Supplier<T> work) {
    UUID previous = CURRENT_ORG.get();
    CURRENT_ORG.set(orgId);
    try {
      return work.get();
    } finally {
      if (previous == null) {
        CURRENT_ORG.remove();
      } else {
        CURRENT_ORG.set(previous);
      }
    }
  }
}
