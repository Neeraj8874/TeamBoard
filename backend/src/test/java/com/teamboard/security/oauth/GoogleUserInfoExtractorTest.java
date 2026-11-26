package com.teamboard.security.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.auth.application.oauth.OAuthIdentity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

class GoogleUserInfoExtractorTest {

  private final GoogleUserInfoExtractor extractor = new GoogleUserInfoExtractor();

  @Test
  void shouldTakeTheStableSubject_andGooglesOwnVerification() {
    OAuthIdentity identity =
        extractor.extract(
            null,
            user(
                Map.of(
                    "sub",
                    "1081",
                    "email",
                    "Ann@Gmail.com",
                    "email_verified",
                    true,
                    "name",
                    "Ann")));

    assertThat(identity.provider()).isEqualTo("google");
    assertThat(identity.subject()).isEqualTo("1081");
    assertThat(identity.verifiedEmail()).hasValue("ann@gmail.com");
    assertThat(identity.name()).hasValue("Ann");
  }

  @Test
  void shouldNotTreatAMissingOrFalseFlagAsVerified() {
    assertThat(extractor.extract(null, user(Map.of("sub", "1", "email", "a@b.c"))).verifiedEmail())
        .isEmpty();
    assertThat(
            extractor
                .extract(
                    null, user(Map.of("sub", "1", "email", "a@b.c", "email_verified", "false")))
                .verifiedEmail())
        .isEmpty();
  }

  @Test
  void shouldFail_withoutASubject() {
    assertThatThrownBy(() -> extractor.extract(null, user(Map.of("email", "a@b.c", "x", "y"))))
        .isInstanceOf(OAuth2AuthenticationException.class)
        .hasMessageContaining("sub");
  }

  private static DefaultOAuth2User user(Map<String, Object> attributes) {
    String nameKey = attributes.containsKey("sub") ? "sub" : "email";
    return new DefaultOAuth2User(List.of(), attributes, nameKey);
  }
}
