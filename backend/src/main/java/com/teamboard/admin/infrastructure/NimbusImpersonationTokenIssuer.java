package com.teamboard.admin.infrastructure;

import com.teamboard.admin.application.Impersonation;
import com.teamboard.admin.application.ImpersonationTokenIssuer;
import com.teamboard.auth.application.AccessToken;
import com.teamboard.security.jwt.AccessTokenClaims;
import com.teamboard.security.jwt.JwtKeyRing;
import com.teamboard.security.jwt.JwtProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Signs impersonation tokens: ordinary RS256 access tokens ({@code typ=at+jwt}, same issuer,
 * audience and key) for the impersonated user, plus the RFC 8693 {@code act} claim {@code {"sub":
 * <super-admin>, "sid": <their session>}}. The resource server treats them like any access token,
 * and the {@code act} claim is what closes security settings to them and puts the super-admin into
 * every audit entry.
 */
@Component
class NimbusImpersonationTokenIssuer implements ImpersonationTokenIssuer {

  private final JwtEncoder encoder;
  private final JwtProperties properties;
  private final JwtKeyRing keyRing;
  private final Clock clock;

  NimbusImpersonationTokenIssuer(
      JwtEncoder encoder, JwtProperties properties, JwtKeyRing keyRing, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.keyRing = keyRing;
    this.clock = clock;
  }

  @Override
  public AccessToken issue(Impersonation impersonation) {
    JwsHeader header =
        JwsHeader.with(SignatureAlgorithm.RS256)
            .keyId(keyRing.signingKey().getKeyID())
            .type(AccessTokenClaims.ACCESS_TOKEN_TYPE)
            .build();
    Map<String, Object> actor =
        Map.of(
            "sub",
            impersonation.impersonatorId().toString(),
            AccessTokenClaims.SESSION_ID,
            impersonation.impersonatorSessionId().toString());
    Instant now = clock.instant();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .audience(List.of(properties.audience()))
            .subject(impersonation.userId().toString())
            .claim(AccessTokenClaims.SESSION_ID, impersonation.id().toString())
            .claim(AccessTokenClaims.ACTOR, actor)
            .id(UUID.randomUUID().toString())
            .issuedAt(now)
            .expiresAt(impersonation.expiresAt())
            .build();
    String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new AccessToken(value, impersonation.expiresAt());
  }
}
