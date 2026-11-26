package com.teamboard.auth.application;

/** One-way, salted, deliberately slow password hashing (Argon2id behind the adapter). */
public interface PasswordHasher {

  /** Returns the self-describing encoded hash, e.g. {@code {argon2}$argon2id$...}. */
  String hash(String rawPassword);
}
