package com.teamboard.auth.application.oauth;

import com.teamboard.auth.domain.oauth.LastSignInMethodException;
import com.teamboard.auth.domain.oauth.OAuthAccount;
import com.teamboard.auth.domain.oauth.OAuthAccountNotFoundException;
import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A user's own linked provider accounts. */
@Service
public class OAuthAccountService {

  private final OAuthAccountRepository accounts;
  private final UserRepository users;
  private final ApplicationEventPublisher events;

  public OAuthAccountService(
      OAuthAccountRepository accounts, UserRepository users, ApplicationEventPublisher events) {
    this.accounts = accounts;
    this.users = users;
    this.events = events;
  }

  @Transactional(readOnly = true)
  public List<OAuthAccount> list(UUID userId) {
    return accounts.findAllOf(userId);
  }

  /**
   * Unlinks the user's account at {@code provider}. Refused when it is the account's only way to
   * sign in (no password, no other link): that would lock the user out for good.
   */
  @Transactional
  public void unlink(UUID userId, String provider) {
    User user = users.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
    List<OAuthAccount> links = accounts.findAllOf(userId);
    if (links.stream().noneMatch(link -> link.provider().equals(provider))) {
      throw new OAuthAccountNotFoundException();
    }
    if (!user.hasPassword() && links.size() == 1) {
      throw new LastSignInMethodException();
    }
    accounts.remove(userId, provider);
    events.publishEvent(new OAuthAccountUnlinkedEvent(userId, provider));
  }
}
