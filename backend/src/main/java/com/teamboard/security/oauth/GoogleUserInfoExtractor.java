package com.teamboard.security.oauth;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import java.util.Map;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

/**
 * Google (OpenID Connect). The claims come from the ID token, whose signature, issuer, audience,
 * expiry and nonce Spring Security has already verified. {@code sub} is Google's stable account id;
 * {@code email_verified} is Google's own statement about the address.
 */
@Component
public class GoogleUserInfoExtractor implements OAuthUserInfoExtractor {

  static final String PROVIDER = "google";

  @Override
  public String provider() {
    return PROVIDER;
  }

  @Override
  public OAuthIdentity extract(OAuth2UserRequest request, OAuth2User user) {
    Map<String, Object> claims = user.getAttributes();
    return new OAuthIdentity(
        PROVIDER,
        UserInfoErrors.requireString(claims.get("sub"), "sub"),
        UserInfoErrors.stringOrNull(claims.get("email")),
        Boolean.parseBoolean(String.valueOf(claims.get("email_verified"))),
        UserInfoErrors.stringOrNull(claims.get("name")));
  }
}
