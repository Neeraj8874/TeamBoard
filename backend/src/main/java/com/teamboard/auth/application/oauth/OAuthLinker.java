package com.teamboard.auth.application.oauth;

import com.teamboard.auth.domain.oauth.InvalidLinkTokenException;
import com.teamboard.auth.domain.oauth.OAuthAccount;
import com.teamboard.auth.domain.oauth.OAuthAccountAlreadyLinkedException;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.User;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates a link once the user has proven who they are (password, and second factor if any). The
 * account owner is told by email, so a link they did not make is noticed.
 */
@Component
public class OAuthLinker {

  private final OAuthAccountRepository accounts;
  private final UserRepository users;
  private final IdGenerator ids;
  private final Clock clock;
  private final ApplicationEventPublisher events;

  public OAuthLinker(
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
   * @throws OAuthAccountAlreadyLinkedException if the provider account was linked meanwhile, or the
   *     user already has a link at this provider
   */
  @Transactional
  public void link(PendingLink link) {
    User user = users.findById(link.userId()).orElseThrow(InvalidLinkTokenException::new);
    try {
      accounts.add(
          new OAuthAccount(
              ids.newId(),
              link.userId(),
              link.provider(),
              link.providerUserId(),
              link.email(),
              clock.instant()));
    } catch (DataIntegrityViolationException alreadyLinked) {
      throw new OAuthAccountAlreadyLinkedException(alreadyLinked);
    }
    events.publishEvent(
        new OAuthAccountLinkedEvent(user.id(), link.provider(), user.email().value(), user.name()));
  }
}
