package com.teamboard.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailAddressTest {

  @Test
  void shouldNormaliseCaseAndWhitespace_soOneMailboxIsOneAccount() {
    assertThat(new EmailAddress("  Alice@Example.COM "))
        .isEqualTo(new EmailAddress("alice@example.com"));
  }

  @Test
  void shouldExposeLocalPart() {
    assertThat(new EmailAddress("alice@example.com").localPart()).isEqualTo("alice");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "alice", "alice@", "@example.com", "a b@example.com", "a@b@c"})
  void shouldReject_whenNotShapedLikeAnEmail(String value) {
    assertThatThrownBy(() -> new EmailAddress(value))
        .isInstanceOf(InvalidEmailAddressException.class);
  }

  @Test
  void shouldReject_whenLongerThanRfc5321Allows() {
    String tooLong = "a".repeat(250) + "@x.io";

    assertThatThrownBy(() -> new EmailAddress(tooLong))
        .isInstanceOf(InvalidEmailAddressException.class);
  }
}
