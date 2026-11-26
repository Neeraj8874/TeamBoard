package com.teamboard.security.jwt;

import static com.teamboard.support.BeanValidation.violationsOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.support.GeneratedKeyMaterial;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JwtPropertiesTest {

  @TempDir Path keyDirectory;

  @BeforeEach
  void generateKeys() throws IOException {
    GeneratedKeyMaterial.writeRsaKeyPair(keyDirectory, "key-2");
    GeneratedKeyMaterial.writeRsaKeyPair(keyDirectory, "key-1");
    // A retired key keeps only its public half.
    Files.delete(keyDirectory.resolve("key-1.private.pem"));
  }

  @Test
  void shouldAcceptActiveKeyPlusVerificationOnlyPreviousKey() {
    JwtProperties properties = properties("key-2", List.of("key-1"));

    assertThat(violationsOf(properties)).isEmpty();
    assertThat(properties.verificationKeyIds()).containsExactly("key-2", "key-1");
  }

  @Test
  void shouldReject_whenActiveKeyFilesAreMissing() {
    JwtProperties properties = properties("missing", List.of());

    assertThat(violationsOf(properties))
        .anyMatch(v -> v.startsWith("activePrivateKeyReadable"))
        .anyMatch(v -> v.startsWith("everyPublicKeyReadable"));
  }

  @Test
  void shouldReject_whenActiveKeyHasNoPrivateKey() {
    JwtProperties properties = properties("key-1", List.of());

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("activePrivateKeyReadable"));
  }

  @Test
  void shouldReject_whenPreviousKeyHasNoPublicKey() {
    JwtProperties properties = properties("key-2", List.of("key-0"));

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("everyPublicKeyReadable"));
  }

  @Test
  void shouldReject_whenActiveKeyIsAlsoListedAsPrevious() {
    JwtProperties properties = properties("key-2", List.of("key-2"));

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("everyKeyIdUnique"));
  }

  @Test
  void shouldReject_whenAccessTokenTtlExceedsOneHour() {
    JwtProperties properties =
        new JwtProperties("iss", "aud", Duration.ofHours(2), keyDirectory, "key-2", List.of());

    assertThat(violationsOf(properties)).anyMatch(v -> v.startsWith("accessTokenTtl"));
  }

  @Test
  void shouldReject_whenKeyIdCouldTraverseOutOfKeyDirectory() throws IOException {
    Path nested = Files.createDirectory(keyDirectory.resolve("nested"));
    JwtProperties properties =
        new JwtProperties("iss", "aud", Duration.ofMinutes(15), nested, "../key-2", List.of());

    assertThat(violationsOf(properties))
        .anyMatch(v -> v.startsWith("activeKeyId"))
        .anyMatch(v -> v.startsWith("activePrivateKeyReadable"));
  }

  @Test
  void shouldExposePreviousKeyIdsAsUnmodifiableCopy() {
    List<String> mutable = new ArrayList<>(List.of("key-1"));
    JwtProperties properties = properties("key-2", mutable);

    mutable.clear();

    assertThat(properties.previousKeyIds()).containsExactly("key-1");
  }

  private JwtProperties properties(String activeKeyId, List<String> previousKeyIds) {
    return new JwtProperties(
        "https://issuer", "aud", Duration.ofMinutes(15), keyDirectory, activeKeyId, previousKeyIds);
  }
}
