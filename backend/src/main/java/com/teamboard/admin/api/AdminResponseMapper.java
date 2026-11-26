package com.teamboard.admin.api;

import com.teamboard.admin.application.ImpersonationGrant;
import com.teamboard.admin.application.ImpersonationView;
import com.teamboard.user.application.UserSummary;
import org.springframework.stereotype.Component;

/** Maps admin read models to responses (hand-written: the models use Optional). */
@Component
public class AdminResponseMapper {

  static final String BEARER = "Bearer";

  public AdminUserResponse toResponse(UserSummary user) {
    return new AdminUserResponse(
        user.id(),
        user.email(),
        user.name(),
        user.emailVerified(),
        user.mfaEnabled(),
        user.superAdmin(),
        user.lockedUntil().orElse(null),
        user.createdAt());
  }

  public ImpersonationResponse toResponse(ImpersonationGrant grant) {
    return new ImpersonationResponse(
        grant.impersonationId(),
        grant.userId(),
        grant.accessToken().value(),
        BEARER,
        grant.accessToken().expiresAt());
  }

  public CurrentImpersonationResponse toResponse(ImpersonationView view) {
    return new CurrentImpersonationResponse(
        view.userId(),
        view.userEmail(),
        view.impersonatorId(),
        view.impersonatorEmail(),
        view.expiresAt());
  }
}
