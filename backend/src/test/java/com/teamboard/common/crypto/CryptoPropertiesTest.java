package com.teamboard.common.crypto;

import static com.teamboard.support.BeanValidation.violationsOf;
import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.support.GeneratedKeyMaterial;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CryptoPropertiesTest {

  @Test
  void shouldAcceptBase64Aes256Key() {
    CryptoProperties properties =
        new CryptoProperties(GeneratedKeyMaterial.randomAes256KeyBase64());

    assertThat(violationsOf(properties)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"not base64 at all!", "c2hvcnQ="})
  void shouldReject_whenKeyIsNotA256BitBase64Value(String key) {
    assertThat(violationsOf(new CryptoProperties(key)))
        .anyMatch(v -> v.startsWith("mfaEncryptionKeyAes256"));
  }

  @Test
  void shouldReject_whenKeyIs128Bits() {
    String aes128 = Base64.getEncoder().encodeToString(new byte[16]);

    assertThat(violationsOf(new CryptoProperties(aes128))).isNotEmpty();
  }

  @Test
  void shouldNeverRenderKeyInToString() {
    String key = GeneratedKeyMaterial.randomAes256KeyBase64();

    assertThat(new CryptoProperties(key).toString()).doesNotContain(key);
  }
}
