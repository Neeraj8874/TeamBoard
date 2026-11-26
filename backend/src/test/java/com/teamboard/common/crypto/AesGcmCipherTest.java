package com.teamboard.common.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.support.GeneratedKeyMaterial;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class AesGcmCipherTest {

  private static final String CONTEXT = "teamboard:test";
  private final byte[] key = randomKey();
  private final AesGcmCipher cipher = new AesGcmCipher(key);

  @Test
  void shouldRoundTrip_withAFreshIvEveryTime() {
    String first = cipher.encrypt("JBSWY3DPEHPK3PXP", CONTEXT);
    String second = cipher.encrypt("JBSWY3DPEHPK3PXP", CONTEXT);

    assertThat(first).startsWith("v1:").doesNotContain("JBSWY3DPEHPK3PXP").isNotEqualTo(second);
    assertThat(cipher.decrypt(first, CONTEXT)).isEqualTo("JBSWY3DPEHPK3PXP");
    assertThat(cipher.decrypt(second, CONTEXT)).isEqualTo("JBSWY3DPEHPK3PXP");
  }

  @Test
  void shouldDetectTampering() {
    byte[] packed = Base64.getDecoder().decode(cipher.encrypt("secret", CONTEXT).substring(3));
    packed[packed.length - 1] ^= 0x01;
    String tampered = "v1:" + Base64.getEncoder().encodeToString(packed);

    assertThatThrownBy(() -> cipher.decrypt(tampered, CONTEXT))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void shouldRefuseAnotherContextOrKey() {
    String encrypted = cipher.encrypt("secret", CONTEXT);
    AesGcmCipher otherKey = new AesGcmCipher(randomKey());

    assertThatThrownBy(() -> cipher.decrypt(encrypted, "teamboard:other"))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> otherKey.decrypt(encrypted, CONTEXT))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void shouldRefuseMalformedValuesAndKeys() {
    assertThatThrownBy(() -> cipher.decrypt("plain", CONTEXT))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> cipher.decrypt("v1:%%%", CONTEXT))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> cipher.decrypt("v1:AAAA", CONTEXT))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new AesGcmCipher(new byte[16]))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(cipher.toString()).doesNotContain(Base64.getEncoder().encodeToString(key));
  }

  private static byte[] randomKey() {
    return Base64.getDecoder().decode(GeneratedKeyMaterial.randomAes256KeyBase64());
  }
}
