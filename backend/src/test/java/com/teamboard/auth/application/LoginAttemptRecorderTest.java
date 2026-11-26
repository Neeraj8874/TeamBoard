package com.teamboard.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.common.web.ClientContext;
import com.teamboard.support.PropertyFixtures;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class LoginAttemptRecorderTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
  private static final ClientContext CLIENT = new ClientContext("10.0.0.1", "agent");
  private static final EmailAddress EMAIL = new EmailAddress("a@example.com");

  private final UserRepository users = mock(UserRepository.class);
  private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
  private final LoginAttemptRecorder recorder =
      new LoginAttemptRecorder(
          users, PropertyFixtures.auth(), events, Clock.fixed(NOW, ZoneOffset.UTC));
  private final User user = User.register(UUID.randomUUID(), EMAIL, "A", "{argon2}h", NOW);

  @Test
  void shouldCountFailure_underARowLock() {
    when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));

    recorder.recordFailure("A@example.com", CLIENT);

    ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
    verify(users).update(saved.capture());
    assertThat(saved.getValue().failedLoginCount()).isEqualTo(1);
    verify(events).publishEvent(new LoginFailedEvent(Optional.of(user.id()), "10.0.0.1"));
  }

  @Test
  void shouldLockAndNotify_onTheFifthFailure() {
    User fourFailures = user;
    for (int i = 0; i < 4; i++) {
      fourFailures = fourFailures.recordFailedLogin(NOW, PropertyFixtures.auth().lockoutPolicy());
    }
    when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(fourFailures));

    recorder.recordFailure("a@example.com", CLIENT);

    verify(events).publishEvent(any(AccountLockedEvent.class));
  }

  @Test
  void shouldNotExtendTheLock_whenAlreadyLocked() {
    User locked = user;
    for (int i = 0; i < 5; i++) {
      locked = locked.recordFailedLogin(NOW, PropertyFixtures.auth().lockoutPolicy());
    }
    when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(locked));

    recorder.recordFailure("a@example.com", CLIENT);

    verify(users, never()).update(any());
  }

  @Test
  void shouldOnlyLog_whenEmailIsUnknownOrMalformed() {
    recorder.recordFailure("not an email", CLIENT);

    verify(users, never()).update(any());
    verify(events).publishEvent(new LoginFailedEvent(Optional.empty(), "10.0.0.1"));
  }

  @Test
  void shouldResetCounter_onlyWhenThereIsSomethingToReset() {
    when(users.findByIdForUpdate(user.id())).thenReturn(Optional.of(user));

    recorder.recordSuccess(user.id());

    verify(users, never()).update(any());
  }
}
