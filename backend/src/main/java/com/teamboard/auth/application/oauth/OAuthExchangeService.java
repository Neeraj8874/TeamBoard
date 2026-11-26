package com.teamboard.auth.application.oauth;

import com.teamboard.auth.application.LoginCompletion;
import com.teamboard.auth.application.LoginOutcome;
import com.teamboard.auth.domain.oauth.InvalidOAuthCodeException;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.web.ClientContext;
import org.springframework.stereotype.Service;

/**
 * The SPA's half of the OAuth handoff: exchanges the one-time code for the normal sign-in outcome.
 * The code works once, for 60 seconds, and only together with the HttpOnly cookie set in the same
 * browser by the provider callback, so a code leaked from a URL is useless elsewhere.
 */
@Service
public class OAuthExchangeService {

  private final OAuthGrantStore grants;
  private final LoginCompletion completion;
  private final OAuthProperties properties;

  public OAuthExchangeService(
      OAuthGrantStore grants, LoginCompletion completion, OAuthProperties properties) {
    this.grants = grants;
    this.completion = completion;
    this.properties = properties;
  }

  /**
   * @param binding the browser-binding cookie value; empty if the cookie was missing
   * @throws InvalidOAuthCodeException if the code is unknown, expired, used or unbound
   */
  public LoginOutcome exchange(String code, String binding, ClientContext client) {
    if (binding.isEmpty()) {
      throw new InvalidOAuthCodeException();
    }
    HandoffGrant grant =
        grants
            .redeemHandoff(code, TokenHashing.sha256Hex(binding))
            .orElseThrow(InvalidOAuthCodeException::new);
    if (grant.linkRequired().isPresent()) {
      PendingLink link = grant.linkRequired().get();
      return new LoginOutcome.LinkRequired(
          grants.issueLink(link, properties.linkTtl()), link.provider(), properties.linkTtl());
    }
    return completion.complete(grant.userId(), client);
  }
}
