package com.teamboard.security.jwt;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;
import org.hibernate.validator.constraints.time.DurationMax;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Access-token signing configuration, validated at startup so a misconfigured key set stops the
 * application instead of producing unverifiable tokens.
 *
 * <p>Keys live as PEM files in {@code keyDirectory}, named by key id: {@code <kid>.private.pem}
 * (PKCS#8) and {@code <kid>.public.pem} (X.509). Key ids are restricted to a safe character set, so
 * a key id can never traverse out of the directory. Because keys are read from the filesystem, they
 * can never be baked into the application artifact.
 *
 * <p>Rotation: the active key signs; previous keys are kept for verification only (they need no
 * private key file) until every token they signed has expired. See docs/AUTHENTICATION.md.
 *
 * @param issuer value of the {@code iss} claim, checked on every incoming token
 * @param audience value of the {@code aud} claim, checked on every incoming token
 * @param accessTokenTtl lifetime of access tokens; capped to keep revocation lag short
 * @param keyDirectory directory holding the PEM files
 * @param activeKeyId {@code kid} of the key used for signing
 * @param previousKeyIds {@code kid}s still trusted for verification after a rotation
 */
@Validated
@ConfigurationProperties("teamboard.jwt")
public record JwtProperties(
    @NotBlank String issuer,
    @NotBlank String audience,
    @NotNull
        @DurationMin(minutes = 1)
        @DurationMax(minutes = AccessTokenClaims.MAX_TOKEN_LIFETIME_MINUTES)
        Duration accessTokenTtl,
    @NotNull Path keyDirectory,
    @NotBlank @Pattern(regexp = KEY_ID_PATTERN) String activeKeyId,
    List<@Pattern(regexp = KEY_ID_PATTERN) String> previousKeyIds) {

  static final String KEY_ID_PATTERN = "^[A-Za-z0-9_-]{1,64}$";
  static final String PRIVATE_KEY_SUFFIX = ".private.pem";
  static final String PUBLIC_KEY_SUFFIX = ".public.pem";

  public JwtProperties {
    previousKeyIds = previousKeyIds == null ? List.of() : List.copyOf(previousKeyIds);
  }

  /** The active key followed by every previous key: the published verification key set. */
  public List<String> verificationKeyIds() {
    return Stream.concat(Stream.of(activeKeyId), previousKeyIds.stream()).toList();
  }

  /** Location of the PKCS#8 private key for {@code keyId}. */
  public Path privateKeyFile(String keyId) {
    return keyDirectory.resolve(keyId + PRIVATE_KEY_SUFFIX);
  }

  /** Location of the X.509 public key for {@code keyId}. */
  public Path publicKeyFile(String keyId) {
    return keyDirectory.resolve(keyId + PUBLIC_KEY_SUFFIX);
  }

  @AssertTrue(message = "the active key's private key file must exist and be readable")
  public boolean isActivePrivateKeyReadable() {
    return isSafeKeyId(activeKeyId) && isReadableFile(privateKeyFile(activeKeyId));
  }

  @AssertTrue(message = "every verification key must have a readable public key file")
  public boolean isEveryPublicKeyReadable() {
    return verificationKeyIds().stream()
        .allMatch(id -> isSafeKeyId(id) && isReadableFile(publicKeyFile(id)));
  }

  @AssertTrue(message = "key ids must be unique (the active key must not be listed as previous)")
  public boolean isEveryKeyIdUnique() {
    return verificationKeyIds().stream().allMatch(new HashSet<>()::add);
  }

  /** Re-checked here because cross-field rules run even when the field pattern fails. */
  private static boolean isSafeKeyId(String keyId) {
    return keyId != null && keyId.matches(KEY_ID_PATTERN);
  }

  private boolean isReadableFile(Path file) {
    return keyDirectory != null && Files.isRegularFile(file) && Files.isReadable(file);
  }
}
