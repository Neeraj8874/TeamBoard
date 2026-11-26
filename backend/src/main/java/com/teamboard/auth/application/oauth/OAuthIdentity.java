package com.teamboard.auth.application.oauth;

import java.io.Serial;
import java.io.Serializable;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Who the provider says signed in, normalised by its {@code OAuthUserInfoExtractor}. Values come
 * from an external party, so the constructor validates them before anything else sees them.
 */
public final class OAuthIdentity implements Serializable {

  @Serial private static final long serialVersionUID = 1L;

  static final int MAX_NAME_LENGTH = 100;
  private static final int MAX_SUBJECT_LENGTH = 255;
  private static final Pattern PROVIDER = Pattern.compile("^[a-z][a-z0-9-]{1,31}$");
  private static final Pattern CONTROL_CHARACTERS = Pattern.compile("\\p{Cntrl}");

  private final String provider;
  private final String subject;
  private final String email;
  private final boolean emailVerified;
  private final String name;

  /**
   * @param provider registration id
   * @param subject the provider's stable user id
   * @param email the provider's email address, if it disclosed one; {@code null} if not
   * @param emailVerified whether the provider vouches that the user controls {@code email}
   * @param name display name, if any; {@code null} if not
   */
  public OAuthIdentity(
      String provider, String subject, String email, boolean emailVerified, String name) {
    this.provider = requireProvider(provider);
    this.subject = requireSubject(subject);
    this.email = email == null || email.isBlank() ? null : email.strip().toLowerCase(Locale.ROOT);
    this.emailVerified = emailVerified && this.email != null;
    this.name = sanitiseName(name);
  }

  private static String requireProvider(String provider) {
    if (provider == null || !PROVIDER.matcher(provider).matches()) {
      throw new IllegalArgumentException("Invalid provider id");
    }
    return provider;
  }

  private static String requireSubject(String subject) {
    if (subject == null || subject.isBlank() || subject.length() > MAX_SUBJECT_LENGTH) {
      throw new IllegalArgumentException("Invalid provider subject");
    }
    return subject;
  }

  private static String sanitiseName(String name) {
    if (name == null) {
      return null;
    }
    String clean = CONTROL_CHARACTERS.matcher(name).replaceAll("").strip();
    if (clean.isEmpty()) {
      return null;
    }
    return clean.length() > MAX_NAME_LENGTH ? clean.substring(0, MAX_NAME_LENGTH) : clean;
  }

  public String provider() {
    return provider;
  }

  public String subject() {
    return subject;
  }

  public Optional<String> email() {
    return Optional.ofNullable(email);
  }

  /** The email, only if the provider verified it. */
  public Optional<String> verifiedEmail() {
    return emailVerified ? Optional.of(email) : Optional.empty();
  }

  public Optional<String> name() {
    return Optional.ofNullable(name);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof OAuthIdentity that
        && provider.equals(that.provider)
        && subject.equals(that.subject);
  }

  @Override
  public int hashCode() {
    return Objects.hash(provider, subject);
  }

  /** Provider and subject only: no email or name in logs. */
  @Override
  public String toString() {
    return "OAuthIdentity[provider=" + provider + ", subject=" + subject + "]";
  }
}
