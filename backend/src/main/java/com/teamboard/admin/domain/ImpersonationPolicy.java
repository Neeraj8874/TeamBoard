package com.teamboard.admin.domain;

import java.util.Optional;
import java.util.UUID;

/**
 * Who may be impersonated. A super-admin can never impersonate themselves (pointless, and it would
 * make the audit trail ambiguous) or another super-admin (that would be a way around the other
 * admin's credentials and MFA).
 */
public final class ImpersonationPolicy {

  private ImpersonationPolicy() {}

  /** The reason {@code impersonatorId} may not impersonate the target, if any. */
  public static Optional<ImpersonationNotAllowedException> check(
      UUID impersonatorId, UUID targetId, boolean targetIsSuperAdmin) {
    if (impersonatorId.equals(targetId)) {
      return Optional.of(
          new ImpersonationNotAllowedException(ImpersonationNotAllowedException.Reason.SELF));
    }
    if (targetIsSuperAdmin) {
      return Optional.of(
          new ImpersonationNotAllowedException(
              ImpersonationNotAllowedException.Reason.SUPER_ADMIN));
    }
    return Optional.empty();
  }
}
