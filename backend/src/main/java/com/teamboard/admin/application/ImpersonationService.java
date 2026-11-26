package com.teamboard.admin.application;

import com.teamboard.admin.domain.ImpersonationPolicy;
import com.teamboard.auth.application.AccessToken;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.user.application.UserDirectoryService;
import com.teamboard.user.application.UserSummary;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * Starts impersonations. Reached only through {@code @RequireSuperAdmin} plus sudo mode.
 *
 * <p>No state is stored besides the audit log: the token is self-contained (30 minutes at most,
 * never refreshed; a longer look needs a new start and a new reason). See {@link
 * ImpersonationSessionService} for ending one.
 */
@Service
public class ImpersonationService {

  private final UserDirectoryService users;
  private final ImpersonationTokenIssuer tokens;
  private final ImpersonationProperties properties;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public ImpersonationService(
      UserDirectoryService users,
      ImpersonationTokenIssuer tokens,
      ImpersonationProperties properties,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events) {
    this.users = users;
    this.tokens = tokens;
    this.properties = properties;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
  }

  /**
   * Issues an impersonation token for {@code targetId}.
   *
   * @param impersonatorId the super-admin
   * @param impersonatorSessionId the super-admin's session; signing it out ends the impersonation
   * @param targetId who to impersonate
   * @param reason the justification, kept in the audit log
   * @throws com.teamboard.user.application.UserNotFoundException no such (live) account
   * @throws com.teamboard.admin.domain.ImpersonationNotAllowedException self or a super-admin
   */
  public ImpersonationGrant start(
      UUID impersonatorId, UUID impersonatorSessionId, UUID targetId, String reason) {
    UserSummary target = users.get(targetId);
    ImpersonationPolicy.check(impersonatorId, targetId, target.superAdmin())
        .ifPresent(refusal -> {
          throw refusal;
        });
    Instant expiresAt = clock.instant().plus(properties.ttl());
    Impersonation impersonation =
        new Impersonation(ids.newId(), targetId, impersonatorId, impersonatorSessionId, expiresAt);
    AccessToken token = tokens.issue(impersonation);
    events.publishEvent(
        new ImpersonationStartedEvent(impersonation.id(), targetId, reason, expiresAt));
    return new ImpersonationGrant(impersonation.id(), targetId, token);
  }
}
