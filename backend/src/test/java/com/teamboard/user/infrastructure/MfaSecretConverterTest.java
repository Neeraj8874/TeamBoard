package com.teamboard.user.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.common.crypto.CryptoProperties;
import com.teamboard.support.GeneratedKeyMaterial;
import org.junit.jupiter.api.Test;

class MfaSecretConverterTest {

  private final MfaSecretConverter converter =
      new MfaSecretConverter(new CryptoProperties(GeneratedKeyMaterial.randomAes256KeyBase64()));

  @Test
  void shouldEncryptOnWrite_andDecryptOnRead() {
    String column = converter.convertToDatabaseColumn("JBSWY3DPEHPK3PXP");

    assertThat(column).startsWith("v1:").doesNotContain("JBSWY3DPEHPK3PXP");
    assertThat(converter.convertToEntityAttribute(column)).isEqualTo("JBSWY3DPEHPK3PXP");
  }

  @Test
  void shouldPassNullThrough() {
    assertThat(converter.convertToDatabaseColumn(null)).isNull();
    assertThat(converter.convertToEntityAttribute(null)).isNull();
  }
}
