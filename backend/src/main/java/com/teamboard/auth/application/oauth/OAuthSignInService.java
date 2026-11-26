package com.teamboard.auth.application.oauth;

import com.teamboard.auth.domain.oauth.OAuthAccount;
import com.teamboard.auth.domain.oauth.OAuthAccountUnavailableException;
import com.teamboard.auth.domain.oauth.OAuthEmailNotVerifiedException;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves a provider identity to an account (ADR-0018):
 *
 * <ol>
 *   <li>already linked: that account;
 *   <li>otherwise the provider must have <em>verified</em> the email, or nothing happens;
 *   <li>an account with that email exists: link required, confirmed with the account's password.
 *       Never linked silently, because a provider's verified email proves control of the mailbox at
 *       the provider, not ownership of the TeamBoard account;
 *   <li>no such account: a new one, without password, with the verified email.
 * </ol>
 */
@Service
public class OAuthSignInService {

  private final OAuthAccountRepository accounts;
  private final UserRepository users;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public OAuthSignInService(
      OAuthAccountRepository accounts,
      UserRepository users,
      IdGenerator ids,
      Clock clock,
      ApplicationEventPublisher events) {
    this.accounts = accounts;
    this.users = users;
    this.ids = ids;
    this.clock = clock;
    this.events = events;
  }

  /**
   * @throws OAuthEmailNotVerifiedException if an unlinked identity has no verified email
   * @throws OAuthAccountUnavailableException if the linked account no longer exists
   */
  @Transactional
  public OAuthSignIn signIn(OAuthIdentity identity) {
    Optional<OAuthAccount> linked =
        accounts.findByProviderSubject(identity.provider(), identity.subject());
    if (linked.isPresent()) {
      UUID userId = linked.get().userId();
      return users
          .findById(userId)
          .map(user -> OAuthSignIn.signedIn(user.id()))
          .orElseThrow(OAuthAccountUnavailableException::new);
    }
    EmailAddress email =
        identity
            .verifiedEmail()
            .map(EmailAddress::new)
            .orElseThrow(OAuthEmailNotVerifiedException::new);
    return users
        .findByEmail(email)
        .map(existing -> OAuthSignIn.linkRequired(pendingLink(existing, identity, email)))
        .orElseGet(() -> OAuthSignIn.signedIn(register(identity, email)));
  }

  private static PendingLink pendingLink(User user, OAuthIdentity identity, EmailAddress email) {
    return new PendingLink(user.id(), identity.provider(), identity.subject(), email.value());
  }

  private UUID register(OAuthIdentity identity, EmailAddress email) {
    Instant now = clock.instant();
    User user = User.registerFromProvider(ids.newId(), email, displayName(identity, email), now);
    users.add(user);
    accounts.add(
        new OAuthAccount(
            ids.newId(), user.id(), identity.provider(), identity.subject(), email.value(), now));
    events.publishEvent(new OAuthUserRegisteredEvent(user.id(), identity.provider()));
    return user.id();
  }

  private static String displayName(OAuthIdentity identity, EmailAddress email) {
    return identity.name().orElseGet(() -> email.value().substring(0, email.value().indexOf('@')));
  }
}
