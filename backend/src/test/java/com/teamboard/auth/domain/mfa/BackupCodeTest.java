package com.teamboard.auth.domain.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamboard.common.crypto.TokenHashing;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

class BackupCodeTest {

  @Test
  void shouldGenerateTenDistinctCodes_inAnUnambiguousAlphabet() {
    List<String> codes = BackupCode.generate(new SecureRandom());

    assertThat(codes).hasSize(10).doesNotHaveDuplicates();
    assertThat(codes)
        .allMatch(code -> code.matches("^([0-9A-HJKMNP-TV-Z]{4}-){3}[0-9A-HJKMNP-TV-Z]{4}$"));
  }

  @Test
  void shouldHashWhatTheUserTyped_ignoringCaseAndSeparators() {
    String code = BackupCode.generate(new SecureRandom()).get(0);
    String expected = TokenHashing.sha256Hex(code.replace("-", ""));

    assertThat(BackupCode.hashOf(code)).hasValue(expected);
    assertThat(BackupCode.hashOf(code.toLowerCase(Locale.ROOT).replace("-", " ")))
        .hasValue(expected);
  }

  @Test
  void shouldRefuseInputsThatCannotBeACode() {
    assertThat(BackupCode.hashOf("123456")).isEmpty();
    assertThat(BackupCode.hashOf("ILOU-ILOU-ILOU-ILOU")).isEmpty();
    assertThat(BackupCode.hashOf("ABCD-EFGH-JKMN-PQRST")).isEmpty();
  }
}
