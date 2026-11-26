package com.teamboard.common.domain;

import java.util.Objects;

/**
 * Base type for every expected, business-level failure.
 *
 * <p>Subclasses carry a stable machine-readable {@code code} (exposed to API clients as the problem
 * type) and an {@link ErrorCategory}. The message is the client-safe detail: it must never contain
 * secrets, internal identifiers of other tenants, or anything that enables user enumeration.
 */
public abstract class DomainException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final String code;
  private final ErrorCategory category;

  /**
   * Preconditions are evaluated inside the {@code super(...)} argument so a bad call fails before
   * {@code Throwable}'s constructor runs, leaving no partially-initialised instance behind (CERT
   * OBJ11-J).
   */
  protected DomainException(String code, ErrorCategory category, String clientSafeMessage) {
    super(requireValid(code, category, clientSafeMessage));
    this.code = code;
    this.category = category;
  }

  /** As above, keeping the internal cause for logs; the cause is never shown to clients. */
  protected DomainException(
      String code, ErrorCategory category, String clientSafeMessage, Throwable cause) {
    super(requireValid(code, category, clientSafeMessage), cause);
    this.code = code;
    this.category = category;
  }

  private static String requireValid(String code, ErrorCategory category, String message) {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(category, "category");
    return message;
  }

  public String code() {
    return code;
  }

  public ErrorCategory category() {
    return category;
  }
}
