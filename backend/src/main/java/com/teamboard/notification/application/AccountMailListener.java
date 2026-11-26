package com.teamboard.notification.application;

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
import com.teamboard.invitation.application.InvitationMailRequestedEvent;
import java.util.Map;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the account emails. Each listener runs after the publishing transaction commits (no email
 * for a rolled-back signup) and asynchronously (SMTP latency never shows in response times, which
 * would otherwise reveal whether an account exists).
 *
 * <p>Links carry the token in the URL <em>fragment</em> ({@code #token=}): browsers never send
 * fragments to servers, so the token cannot end up in access logs, proxies or {@code Referer}
 * headers. The SPA reads it and posts it to the API.
 */
@Component
public class AccountMailListener {

  private final MailSender mailSender;
  private final MailTemplateRenderer renderer;
  private final NotificationProperties properties;

  public AccountMailListener(
      MailSender mailSender, MailTemplateRenderer renderer, NotificationProperties properties) {
    this.mailSender = mailSender;
    this.renderer = renderer;
    this.properties = properties;
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onVerificationRequested(EmailVerificationRequestedEvent event) {
    send(
        "verify-email",
        event.email(),
        Map.of(
            "name",
            event.name(),
            "link",
            link("/verify-email#token=", event.token()),
            "validity",
            Durations.humanReadable(event.validity())));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onExistingAccountSignup(ExistingAccountSignupAttemptedEvent event) {
    send(
        "account-exists",
        event.email(),
        Map.of("name", event.name(), "link", link("/forgot-password", "")));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onPasswordResetRequested(PasswordResetRequestedEvent event) {
    send(
        "password-reset",
        event.email(),
        Map.of(
            "name",
            event.name(),
            "link",
            link("/reset-password#token=", event.token()),
            "validity",
            Durations.humanReadable(event.validity())));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onPasswordChanged(PasswordChangedEvent event) {
    send(
        "password-changed",
        event.email(),
        Map.of("name", event.name(), "link", link("/forgot-password", "")));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onAccountLocked(AccountLockedEvent event) {
    send(
        "account-locked",
        event.email(),
        Map.of(
            "name",
            event.name(),
            "lockedUntil",
            event.lockedUntil().toString(),
            "link",
            link("/forgot-password", "")));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onInvitationRequested(InvitationMailRequestedEvent event) {
    send(
        "invitation",
        event.email(),
        Map.of(
            "inviter",
            event.inviterName(),
            "organization",
            event.organizationName(),
            "role",
            event.role().name(),
            "link",
            link("/invitations/accept#token=", event.token()),
            "validity",
            Durations.humanReadable(event.validity())));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onMfaDisabled(MfaDisabledEvent event) {
    send(
        "mfa-disabled",
        event.email(),
        Map.of("name", event.name(), "link", link("/forgot-password", "")));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onEmailChangeRequested(EmailChangeRequestedEvent event) {
    send(
        "email-change-verify",
        event.newEmail(),
        Map.of(
            "name",
            event.name(),
            "link",
            link("/confirm-email-change#token=", event.token()),
            "validity",
            Durations.humanReadable(event.validity())));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onEmailAlreadyRegistered(EmailAlreadyRegisteredNoticeEvent event) {
    send("email-already-registered", event.email(), Map.of("name", event.name()));
  }

  /** Goes to the OLD address; the new one is masked in case the old mailbox is no longer theirs. */
  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onEmailChanged(EmailChangedEvent event) {
    send(
        "email-changed",
        event.previousEmail(),
        Map.of("name", event.name(), "newEmail", EmailMasking.mask(event.newEmail())));
  }

  @Async
  @TransactionalEventListener(fallbackExecution = true)
  public void onOAuthAccountLinked(OAuthAccountLinkedEvent event) {
    send(
        "oauth-linked",
        event.email(),
        Map.of(
            "name",
            event.name(),
            "provider",
            ProviderNames.displayName(event.provider()),
            "link",
            link("/forgot-password", "")));
  }

  private void send(String template, String to, Map<String, String> values) {
    mailSender.send(renderer.render(template, to, values));
  }

  private String link(String path, String token) {
    return properties.frontendBaseUrl() + path + token;
  }
}
