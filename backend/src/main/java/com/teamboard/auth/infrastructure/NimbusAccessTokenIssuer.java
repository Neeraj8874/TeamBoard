package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.AccessToken;
import com.teamboard.auth.application.AccessTokenIssuer;
import com.teamboard.security.jwt.AccessTokenClaims;
import com.teamboard.security.jwt.JwtKeyRing;
import com.teamboard.security.jwt.JwtProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues RS256 access tokens: header {@code alg}, {@code kid}, {@code typ=at+jwt}; claims {@code
 * iss}, {@code aud}, {@code sub}, {@code sid}, {@code iat}, {@code exp} and a unique {@code jti}
 * (RFC 9068), so two tokens are never byte-identical and each can be traced in logs. No roles, no
 * email, no other personal data: the token is readable by anyone who holds it.
 */
@Component
class NimbusAccessTokenIssuer implements AccessTokenIssuer {

  private final JwtEncoder encoder;
  private final JwtProperties properties;
  private final JwtKeyRing keyRing;
  private final Clock clock;

  NimbusAccessTokenIssuer(
      JwtEncoder encoder, JwtProperties properties, JwtKeyRing keyRing, Clock clock) {
    this.encoder = encoder;
    this.properties = properties;
    this.keyRing = keyRing;
    this.clock = clock;
  }

  @Override
  public AccessToken issue(UUID userId, UUID sessionId) {
    Instant now = clock.instant();
    Instant expiresAt = now.plus(properties.accessTokenTtl());
    JwsHeader header =
        JwsHeader.with(SignatureAlgorithm.RS256)
            .keyId(keyRing.signingKey().getKeyID())
            .type(AccessTokenClaims.ACCESS_TOKEN_TYPE)
            .build();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .audience(List.of(properties.audience()))
            .subject(userId.toString())
            .claim(AccessTokenClaims.SESSION_ID, sessionId.toString())
            .id(UUID.randomUUID().toString())
            .issuedAt(now)
            .expiresAt(expiresAt)
            .build();
    String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new AccessToken(value, expiresAt);
  }
}
