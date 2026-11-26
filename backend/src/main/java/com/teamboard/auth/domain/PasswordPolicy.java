package com.teamboard.auth.domain;

import com.teamboard.user.domain.EmailAddress;
import java.util.Locale;
import java.util.Set;

/**
 * NIST SP 800-63B style password rules: a length floor, a cap, and a block-list of known-breached
 * passwords. No composition rules ("one digit, one symbol"); they push users towards predictable
 * patterns without adding real entropy.
 */
public final class PasswordPolicy {

  /**
   * Upper bound on any password we will hash. Argon2 cost grows with input size, so an unbounded
   * field would be a cheap denial-of-service lever. 128 characters fits every passphrase manager.
   */
  public static final int MAX_LENGTH = 128;

  /**
   * Shorter local parts ("a", "jo") occur inside countless good passphrases; matching them would
   * reject strong passwords while adding nothing an attacker could exploit.
   */
  static final int MIN_LOCAL_PART_LENGTH_TO_CHECK = 4;

  private final int minLength;
  private final Set<String> commonPasswords;

  /**
   * @param minLength minimum number of characters (the spec requires at least 12)
   * @param commonPasswords lower-cased block-list entries
   */
  public PasswordPolicy(int minLength, Set<String> commonPasswords) {
    this.minLength = minLength;
    this.commonPasswords = Set.copyOf(commonPasswords);
  }

  /**
   * Rejects {@code candidate} with a reason the user can act on.
   *
   * @throws WeakPasswordException if any rule is violated
   */
  public void check(String candidate, EmailAddress owner) {
    int length = candidate.codePointCount(0, candidate.length());
    if (length < minLength) {
      throw new WeakPasswordException("must be at least " + minLength + " characters long");
    }
    if (length > MAX_LENGTH) {
      throw new WeakPasswordException("must be at most " + MAX_LENGTH + " characters long");
    }
    String normalised = candidate.toLowerCase(Locale.ROOT);
    if (commonPasswords.contains(normalised)) {
      throw new WeakPasswordException("is too common; choose a less predictable passphrase");
    }
    if (containsOwnersEmail(normalised, owner)) {
      throw new WeakPasswordException("must not contain your email address");
    }
  }

  private static boolean containsOwnersEmail(String normalisedCandidate, EmailAddress owner) {
    String localPart = owner.localPart();
    return normalisedCandidate.contains(owner.value())
        || localPart.length() >= MIN_LOCAL_PART_LENGTH_TO_CHECK
            && normalisedCandidate.contains(localPart);
  }

  public int minLength() {
    return minLength;
  }
}
