package com.teamboard.user.application;

import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.User;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence port for {@link User}. Soft-deleted users are invisible through every method.
 *
 * <p>The {@code ForUpdate} variants take a row lock until the transaction ends. They exist for
 * read-modify-write sequences such as counting failed logins, where two concurrent requests must
 * not both read the same count (which would let a parallel brute force exceed the lockout limit).
 */
public interface UserRepository {

  Optional<User> findById(UUID id);

  Optional<User> findByEmail(EmailAddress email);

  Optional<User> findByIdForUpdate(UUID id);

  Optional<User> findByEmailForUpdate(EmailAddress email);

  /** Inserts a new user. Fails if the email is already registered. */
  void add(User user);

  /** Writes the state of an existing user. */
  void update(User user);
}
