package com.teamboard.auth.application;

import com.teamboard.common.web.ClientContext;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * The last step of every sign-in (password, second factor, OAuth): starts the session and announces
 * it. {@link LoginSucceededEvent} also marks the session as recently authenticated (sudo mode).
 */
@Component
public class SessionStarter {

  private final RefreshTokenService refreshTokens;
  private final ApplicationEventPublisher events;

  public SessionStarter(RefreshTokenService refreshTokens, ApplicationEventPublisher events) {
    this.refreshTokens = refreshTokens;
    this.events = events;
  }

  /** Starts a session for a fully authenticated user. */
  public TokenPair start(UUID userId, ClientContext client) {
    TokenPair tokens = refreshTokens.startSession(userId, client);
    events.publishEvent(new LoginSucceededEvent(userId, tokens.sessionId(), client.ipAddress()));
    return tokens;
  }
}
