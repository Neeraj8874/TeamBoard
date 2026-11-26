package com.teamboard.auth.application.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.auth.domain.oauth.OAuthAccount;
import com.teamboard.auth.domain.oauth.OAuthAccountUnavailableException;
import com.teamboard.auth.domain.oauth.OAuthEmailNotVerifiedException;
import com.teamboard.common.id.UuidV7Generator;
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

class OAuthSignInServiceTest {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
  private final OAuthAccountRepository accounts = mock(OAuthAccountRepository.class);
  private final UserRepository users = mock(UserRepository.class);
  private final OAuthSignInService service =
      new OAuthSignInService(
          accounts,
          users,
          new UuidV7Generator(Clock.systemUTC()),
          Clock.fixed(NOW, ZoneOffset.UTC),
          mock(ApplicationEventPublisher.class));
  private final OAuthIdentity identity =
      new OAuthIdentity("google", "sub-1", "ann@example.com", true, null);

  @Test
  void shouldSignInTheLinkedAccount_evenIfTheProviderEmailChanged() {
    User linked = existingUser("other@example.com");
    when(accounts.findByProviderSubject("google", "sub-1"))
        .thenReturn(Optional.of(link(linked.id())));
    when(users.findById(linked.id())).thenReturn(Optional.of(linked));

    OAuthSignIn result = service.signIn(identity);

    assertThat(result.userId()).isEqualTo(linked.id());
    assertThat(result.linkRequired()).isEmpty();
  }

  @Test
  void shouldRefuse_whenTheLinkedAccountIsGone() {
    when(accounts.findByProviderSubject("google", "sub-1"))
        .thenReturn(Optional.of(link(UUID.randomUUID())));

    assertThatThrownBy(() -> service.signIn(identity))
        .isInstanceOf(OAuthAccountUnavailableException.class);
  }

  @Test
  void shouldAskToConfirmAndNeverLinkSilently_whenTheEmailIsTaken() {
    User existing = existingUser("ann@example.com");
    when(users.findByEmail(new EmailAddress("ann@example.com"))).thenReturn(Optional.of(existing));

    OAuthSignIn result = service.signIn(identity);

    assertThat(result.userId()).isEqualTo(existing.id());
    assertThat(result.linkRequired())
        .hasValue(new PendingLink(existing.id(), "google", "sub-1", "ann@example.com"));
    verify(accounts, never()).add(any());
  }

  @Test
  void shouldCreateAVerifiedPasswordlessAccount_namedAfterTheEmail() {
    when(users.findByEmail(any())).thenReturn(Optional.empty());
    ArgumentCaptor<User> created = ArgumentCaptor.forClass(User.class);

    OAuthSignIn result = service.signIn(identity);

    verify(users).add(created.capture());
    assertThat(created.getValue().id()).isEqualTo(result.userId());
    assertThat(created.getValue().hasPassword()).isFalse();
    assertThat(created.getValue().emailVerifiedAt()).hasValue(NOW);
    assertThat(created.getValue().name()).isEqualTo("ann");
    verify(accounts).add(any(OAuthAccount.class));
  }

  @Test
  void shouldNeitherCreateNorLink_withoutAVerifiedEmail() {
    OAuthIdentity unverified = new OAuthIdentity("google", "sub-2", "ann@example.com", false, "A");

    assertThatThrownBy(() -> service.signIn(unverified))
        .isInstanceOf(OAuthEmailNotVerifiedException.class);
    verify(users, never()).add(any());
  }

  private static User existingUser(String email) {
    return User.register(UUID.randomUUID(), new EmailAddress(email), "Ann", "{x}h", NOW);
  }

  private static OAuthAccount link(UUID userId) {
    return new OAuthAccount(UUID.randomUUID(), userId, "google", "sub-1", "ann@example.com", NOW);
  }
}
