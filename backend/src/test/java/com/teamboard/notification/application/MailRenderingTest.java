package com.teamboard.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.teamboard.auth.application.AccountLockedEvent;
import com.teamboard.auth.application.EmailVerificationRequestedEvent;
import com.teamboard.auth.application.ExistingAccountSignupAttemptedEvent;
import com.teamboard.auth.application.PasswordChangedEvent;
import com.teamboard.auth.application.PasswordResetRequestedEvent;
import com.teamboard.auth.application.account.EmailAlreadyRegisteredNoticeEvent;
import com.teamboard.auth.application.account.EmailChangeRequestedEvent;
import com.teamboard.auth.application.account.EmailChangedEvent;
import com.teamboard.auth.application.mfa.MfaDisabledEvent;
import com.teamboard.auth.application.oauth.OAuthAccountLinkedEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.DefaultResourceLoader;

class MailRenderingTest {

  private static final String FRONTEND = "https://app.example.com";

  private final MailTemplateRenderer renderer =
      new MailTemplateRenderer(new DefaultResourceLoader());
  private final MailSender sender = mock(MailSender.class);
  private final AccountMailListener listener =
      new AccountMailListener(
          sender, renderer, new NotificationProperties("no-reply@example.com", FRONTEND));

  @Test
  void shouldPutTheTokenInTheUrlFragment_soItNeverReachesServerLogs() {
    listener.onVerificationRequested(
        new EmailVerificationRequestedEvent(
            "a@example.com", "Alice", "tok123", Duration.ofHours(24)));

    OutgoingMail mail = sent();
    assertThat(mail.to()).isEqualTo("a@example.com");
    assertThat(mail.subject()).isEqualTo("Verify your TeamBoard email address");
    assertThat(mail.body())
        .contains("Hello Alice,")
        .contains(FRONTEND + "/verify-email#token=tok123")
        .contains("expires in 24 hours")
        .doesNotContain("{{");
  }

  @Test
  void shouldRenderEveryAccountEmail() {
    listener.onPasswordResetRequested(
        new PasswordResetRequestedEvent("a@example.com", "A", "t", Duration.ofMinutes(30)));
    assertThat(sent().body()).contains("/reset-password#token=t").contains("30 minutes");

    listener.onExistingAccountSignup(new ExistingAccountSignupAttemptedEvent("a@example.com", "A"));
    assertThat(sent().subject()).contains("tried to create");

    listener.onPasswordChanged(PasswordChangedEvent.reset(UUID.randomUUID(), "a@example.com", "A"));
    assertThat(sent().subject()).contains("password was changed");

    listener.onAccountLocked(
        new AccountLockedEvent(
            UUID.randomUUID(), "a@example.com", "A", Instant.parse("2026-01-01T10:15:00Z")));
    assertThat(sent().body()).contains("2026-01-01T10:15:00Z");
  }

  @Test
  void shouldRenderEveryAccountSecurityEmail() {
    listener.onMfaDisabled(new MfaDisabledEvent(UUID.randomUUID(), "a@example.com", "A"));
    assertThat(sent().subject()).contains("Two-factor authentication was turned off");

    listener.onEmailChangeRequested(
        new EmailChangeRequestedEvent("new@example.com", "A", "t2", Duration.ofHours(1)));
    OutgoingMail confirm = sent();
    assertThat(confirm.to()).isEqualTo("new@example.com");
    assertThat(confirm.body()).contains("/confirm-email-change#token=t2").contains("1 hour");

    listener.onEmailAlreadyRegistered(new EmailAlreadyRegisteredNoticeEvent("b@example.com", "B"));
    assertThat(sent().subject()).contains("Someone tried to use your email");

    listener.onEmailChanged(
        new EmailChangedEvent(UUID.randomUUID(), "old@example.com", "jane@new.example", "A"));
    OutgoingMail changed = sent();
    assertThat(changed.to()).isEqualTo("old@example.com");
    assertThat(changed.body()).contains("j***@new.example").doesNotContain("jane@");

    listener.onOAuthAccountLinked(
        new OAuthAccountLinkedEvent(UUID.randomUUID(), "github", "a@example.com", "A"));
    OutgoingMail linked = sent();
    assertThat(linked.subject())
        .isEqualTo("A new sign-in method was added to your TeamBoard account");
    assertThat(linked.body()).contains("A GitHub account was just linked");
  }

  @Test
  void shouldFail_whenAPlaceholderHasNoValue() {
    assertThatThrownBy(() -> renderer.render("verify-email", "a@example.com", Map.of("name", "A")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("No value for mail placeholder");
  }

  @Test
  void shouldFail_whenTemplateDoesNotExist() {
    assertThatThrownBy(() -> renderer.render("missing", "a@example.com", Map.of()))
        .hasMessageContaining("missing");
  }

  @Test
  void shouldNeverLogMailBodies() {
    assertThat(new OutgoingMail("a@example.com", "S", "secret-link").toString())
        .doesNotContain("secret-link")
        .doesNotContain("a@example.com");
  }

  @Test
  void shouldFormatDurationsForHumans() {
    assertThat(Durations.humanReadable(Duration.ofHours(1))).isEqualTo("1 hour");
    assertThat(Durations.humanReadable(Duration.ofHours(24))).isEqualTo("24 hours");
    assertThat(Durations.humanReadable(Duration.ofMinutes(90))).isEqualTo("90 minutes");
  }

  private OutgoingMail sent() {
    ArgumentCaptor<OutgoingMail> mail = ArgumentCaptor.forClass(OutgoingMail.class);
    verify(sender, atLeastOnce()).send(mail.capture());
    return mail.getValue();
  }
}
