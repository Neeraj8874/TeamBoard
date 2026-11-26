package com.teamboard.admin.application;

import com.teamboard.auth.application.RevokedSessions;
import com.teamboard.user.application.UserDirectoryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/** Describing and ending the impersonation the current token belongs to. */
@Service
public class ImpersonationSessionService {

  private final UserDirectoryService users;
  private final RevokedSessions revokedSessions;
  private final ApplicationEventPublisher events;

  public ImpersonationSessionService(
      UserDirectoryService users,
      RevokedSessions revokedSessions,
      ApplicationEventPublisher events) {
    this.users = users;
    this.revokedSessions = revokedSessions;
    this.events = events;
  }

  /** For the SPA's banner: who is impersonating whom, and until when. */
  public ImpersonationView describe(UUID userId, UUID impersonatorId, Instant expiresAt) {
    return new ImpersonationView(
        userId,
        users.get(userId).email(),
        impersonatorId,
        users.get(impersonatorId).email(),
        expiresAt);
  }

  /** Ends the impersonation: its token is rejected from the next request on. */
  public void end(UUID impersonationId, UUID userId) {
    revokedSessions.revoke(List.of(impersonationId));
    events.publishEvent(new ImpersonationEndedEvent(impersonationId, userId));
  }
}
