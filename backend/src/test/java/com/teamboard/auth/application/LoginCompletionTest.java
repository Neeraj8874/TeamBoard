package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.teamboard.auth.application.mfa.MfaChallenge;
import com.teamboard.auth.application.mfa.MfaChallenges;
import com.teamboard.auth.application.mfa.MfaProperties;
import com.teamboard.auth.application.oauth.OAuthLinker;
import com.teamboard.auth.application.oauth.PendingLink;
import com.teamboard.common.web.ClientContext;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.MfaState;
import com.teamboard.user.domain.User;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoginCompletionTest {

  private static final ClientContext CLIENT = new ClientContext("10.0.0.1", "agent");
  private final UserRepository users = mock(UserRepository.class);
  private final LoginAttemptRecorder attempts = mock(LoginAttemptRecorder.class);
  private final SessionStarter sessions = mock(SessionStarter.class);
  private final MfaChallenges challenges = mock(MfaChallenges.class);
  private final OAuthLinker linker = mock(OAuthLinker.class);
  private final LoginCompletion completion =
      new LoginCompletion(
          users,
          attempts,
          sessions,
          challenges,
          new MfaProperties("TeamBoard", Duration.ofMinutes(5)),
          linker);
  private final UUID userId = UUID.randomUUID();
  private final PendingLink link = new PendingLink(userId, "google", "s", "a@example.com");

  @Test
  void shouldStartTheSessionAndLinkAtOnce_withoutMfa() {
    givenUser(MfaState.NONE);
    TokenPair tokens = mock(TokenPair.class);
    when(sessions.start(userId, CLIENT)).thenReturn(tokens);

    LoginOutcome outcome = completion.complete(userId, Optional.of(link), CLIENT);

    assertThat(outcome).isEqualTo(new LoginOutcome.Authenticated(tokens));
    verify(linker).link(link);
    verify(attempts).recordSuccess(userId);
  }

  @Test
  void shouldOnlyChallengeAndDeferTheLink_withMfa() {
    givenUser(MfaState.enrolling("SECRET").confirmedAt(1));
    when(challenges.issue(new MfaChallenge(userId, Optional.of(link)), Duration.ofMinutes(5)))
        .thenReturn("mfa-token");

    LoginOutcome outcome = completion.complete(userId, Optional.of(link), CLIENT);

    assertThat(outcome).isEqualTo(new LoginOutcome.MfaRequired("mfa-token", Duration.ofMinutes(5)));
    assertThat(outcome.toString()).doesNotContain("mfa-token");
    verifyNoInteractions(sessions, linker);
    verify(attempts, never()).recordSuccess(any());
  }

  private void givenUser(MfaState mfa) {
    User user =
        User.register(userId, new EmailAddress("a@example.com"), "A", "{x}h", Instant.now())
            .withMfa(mfa);
    when(users.findById(userId)).thenReturn(Optional.of(user));
  }
}
