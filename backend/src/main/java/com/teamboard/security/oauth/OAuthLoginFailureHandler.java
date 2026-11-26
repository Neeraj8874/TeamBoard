package com.teamboard.security.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * The provider flow failed (user cancelled, state mismatch, invalid ID token, ...). The SPA gets
 * one of two fixed error codes; the provider's own description is logged, never reflected.
 */
@Component
public class OAuthLoginFailureHandler implements AuthenticationFailureHandler {

  static final String FAILED = "oauth-failed";
  static final String CANCELLED = "oauth-cancelled";
  private static final String ACCESS_DENIED = "access_denied";
  private static final Pattern SAFE_CODE = Pattern.compile("^[A-Za-z0-9_.-]{1,64}$");
  private static final Logger LOG = LoggerFactory.getLogger(OAuthLoginFailureHandler.class);

  private final OAuthRedirects redirects;

  public OAuthLoginFailureHandler(OAuthRedirects redirects) {
    this.redirects = redirects;
  }

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    String error =
        exception instanceof OAuth2AuthenticationException oauth
            ? oauth.getError().getErrorCode()
            : exception.getClass().getSimpleName();
    LOG.info(
        "OAuth sign-in failed: {}", SAFE_CODE.matcher(error).matches() ? error : "unrecognised");
    response.sendRedirect(redirects.withError(ACCESS_DENIED.equals(error) ? CANCELLED : FAILED));
  }
}
