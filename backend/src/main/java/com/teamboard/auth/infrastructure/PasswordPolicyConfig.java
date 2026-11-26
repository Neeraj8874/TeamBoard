package com.teamboard.auth.infrastructure;

import com.teamboard.auth.application.AuthProperties;
import com.teamboard.auth.domain.PasswordPolicy;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/** Builds the {@link PasswordPolicy} with the bundled common-password list. */
@Configuration(proxyBeanMethods = false)
public class PasswordPolicyConfig {

  static final String COMMON_PASSWORDS = "security/common-passwords.txt";

  @Bean
  public PasswordPolicy passwordPolicy(AuthProperties properties) {
    return new PasswordPolicy(properties.password().minLength(), loadCommonPasswords());
  }

  /** One password per line; blank lines and {@code #} comments are ignored. */
  static Set<String> loadCommonPasswords() {
    ClassPathResource resource = new ClassPathResource(COMMON_PASSWORDS);
    try (BufferedReader reader =
        new BufferedReader(
            new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
      return reader
          .lines()
          .map(String::strip)
          .filter(line -> !line.isEmpty() && !line.startsWith("#"))
          .map(line -> line.toLowerCase(Locale.ROOT))
          .collect(Collectors.toUnmodifiableSet());
    } catch (IOException e) {
      throw new UncheckedIOException("Common-password list " + COMMON_PASSWORDS + " missing", e);
    }
  }
}
