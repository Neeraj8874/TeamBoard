package com.teamboard.security.apikey;

import com.teamboard.apikey.application.ApiKeyAuthenticator;
import com.teamboard.apikey.application.VerifiedApiKey;
import com.teamboard.security.authentication.ApiKeyAuthenticationToken;
import com.teamboard.security.authentication.ApiKeyPrincipal;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

/**
 * Verifies {@link ApiKeyAuthenticationToken}s. Every failure is the same {@link
 * BadCredentialsException}, so a client cannot tell an unknown key from a revoked or expired one.
 */
public class ApiKeyAuthenticationProvider implements AuthenticationProvider {

  private final ApiKeyAuthenticator authenticator;

  public ApiKeyAuthenticationProvider(ApiKeyAuthenticator authenticator) {
    this.authenticator = authenticator;
  }

  @Override
  public Authentication authenticate(Authentication authentication) {
    if (!(authentication instanceof ApiKeyAuthenticationToken token)) {
      throw new BadCredentialsException("Not an API key authentication");
    }
    String presented =
        token.presentedKey().orElseThrow(() -> new BadCredentialsException("No API key presented"));
    VerifiedApiKey key =
        authenticator
            .authenticate(presented)
            .orElseThrow(() -> new BadCredentialsException("Invalid API key"));
    return ApiKeyAuthenticationToken.verified(
        new ApiKeyPrincipal(key.keyId(), key.orgId(), key.createdBy(), key.scopes()));
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return ApiKeyAuthenticationToken.class.isAssignableFrom(authentication);
  }
}
