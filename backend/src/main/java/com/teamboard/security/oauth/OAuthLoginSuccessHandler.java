package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.HandoffGrant;
import com.teamboard.auth.application.oauth.OAuthGrantStore;
import com.teamboard.auth.application.oauth.OAuthProperties;
import com.teamboard.auth.application.oauth.OAuthSignIn;
import com.teamboard.auth.application.oauth.OAuthSignInService;
import com.teamboard.common.crypto.SecureTokenGenerator;
import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.common.domain.DomainException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * The provider authenticated the user. Resolve the account, then hand off to the SPA (the spec's
 * code handoff): a one-time, 60-second code in the redirect URL, bound to this browser by an
 * HttpOnly cookie. No token ever appears in a URL, and no session starts until the SPA exchanges
 * the code.
 */
@Component
public class OAuthLoginSuccessHandler implements AuthenticationSuccessHandler {

  private final OAuthSignInService signIn;
  private final OAuthGrantStore grants;
  private final OAuthProperties properties;
  private final OAuthRedirects redirects;
  private final OAuthCookies cookies;
  private final SecureTokenGenerator generator;

  public OAuthLoginSuccessHandler(
      OAuthSignInService signIn,
      OAuthGrantStore grants,
      OAuthProperties properties,
      OAuthRedirects redirects,
      OAuthCookies cookies,
      SecureTokenGenerator generator) {
    this.signIn = signIn;
    this.grants = grants;
    this.properties = properties;
    this.redirects = redirects;
    this.cookies = cookies;
    this.generator = generator;
  }

  @Override
  public void onAuthenticationSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    if (!(authentication.getPrincipal() instanceof OAuthIdentified principal)) {
      response.sendRedirect(redirects.withError(OAuthLoginFailureHandler.FAILED));
      return;
    }
    try {
      OAuthSignIn result = signIn.signIn(principal.identity());
      String binding = generator.newToken();
      String code =
          grants.issueHandoff(
              new HandoffGrant(result.userId(), result.linkRequired()),
              TokenHashing.sha256Hex(binding),
              properties.handoffTtl());
      response.addHeader(HttpHeaders.SET_COOKIE, cookies.handoff(binding, properties.handoffTtl()));
      response.sendRedirect(redirects.withCode(code));
    } catch (DomainException refused) {
      response.sendRedirect(redirects.withError(refused.code()));
    }
  }
}
