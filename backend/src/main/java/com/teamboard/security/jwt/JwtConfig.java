package com.teamboard.security.jwt;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.teamboard.auth.application.RevokedSessions;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Access-token signing and verification with Nimbus.
 *
 * <p>The decoder is built by hand rather than from a JWK-set URI so every check is explicit and
 * reviewable here: only RS256 (so {@code alg: none} and HS256-with-the-public-key confusion are
 * impossible), only keys from our key ring selected by {@code kid}, {@code typ} must be {@code
 * at+jwt}, and then issuer, audience, expiry, subject, and the session deny-list.
 */
@Configuration(proxyBeanMethods = false)
public class JwtConfig {

  @Bean
  public JwtKeyRing jwtKeyRing(JwtProperties properties) {
    return JwtKeyRing.load(properties);
  }

  /** Signs with the active key only; its {@code kid} goes into every token header. */
  @Bean
  public JwtEncoder jwtEncoder(JwtKeyRing keyRing) {
    return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(keyRing.signingKey())));
  }

  @Bean
  public JwtDecoder jwtDecoder(
      JwtKeyRing keyRing, JwtProperties properties, RevokedSessions revokedSessions, Clock clock) {
    DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(
        new JWSVerificationKeySelector<>(
            JWSAlgorithm.RS256, new ImmutableJWKSet<>(keyRing.verificationKeys())));
    processor.setJWSTypeVerifier(
        new DefaultJOSEObjectTypeVerifier<>(
            new JOSEObjectType(AccessTokenClaims.ACCESS_TOKEN_TYPE)));
    // Claims are validated by Spring's validators below; Nimbus' own claim checks would duplicate
    // them with a different, implicit clock skew.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});
    NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
    decoder.setJwtValidator(accessTokenValidator(properties, revokedSessions, clock));
    return decoder;
  }

  static OAuth2TokenValidator<Jwt> accessTokenValidator(
      JwtProperties properties, RevokedSessions revokedSessions, Clock clock) {
    JwtTimestampValidator expiry = new JwtTimestampValidator(AccessTokenClaims.ALLOWED_CLOCK_SKEW);
    expiry.setClock(clock);
    return new DelegatingOAuth2TokenValidator<>(
        List.of(
            expiry,
            new JwtClaimValidator<>(JwtClaimNames.EXP, exp -> exp != null),
            new JwtIssuerValidator(properties.issuer()),
            new JwtClaimValidator<Collection<String>>(
                JwtClaimNames.AUD, aud -> aud != null && aud.contains(properties.audience())),
            new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank()),
            new RevokedSessionValidator(revokedSessions),
            new ImpersonatorSessionValidator(revokedSessions)));
  }
}
