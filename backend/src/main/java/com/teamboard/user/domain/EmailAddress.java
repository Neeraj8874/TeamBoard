package com.teamboard.user.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A normalised email address: trimmed and lower-cased, so {@code Alice@Example.com} and {@code
 * alice@example.com} are the same account and cannot be registered twice.
 *
 * <p>The shape check is deliberately loose (one {@code @}, no whitespace); real validation happens
 * by sending a verification email. The length cap follows RFC 5321.
 *
 * @param value the normalised address
 */
public record EmailAddress(String value) {

  public static final int MAX_LENGTH = 254;
  private static final Pattern SHAPE = Pattern.compile("^[^@\\s]+@[^@\\s]+$");

  public EmailAddress {
    if (value == null) {
      throw new InvalidEmailAddressException();
    }
    value = value.strip().toLowerCase(Locale.ROOT);
    if (value.length() > MAX_LENGTH || !SHAPE.matcher(value).matches()) {
      throw new InvalidEmailAddressException();
    }
  }

  /** The part before the {@code @}, used by the password policy. */
  public String localPart() {
    return value.substring(0, value.indexOf('@'));
  }

  @Override
  public String toString() {
    return value;
  }
}
