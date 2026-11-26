package com.teamboard.seed.application;

import com.teamboard.auth.application.PasswordHasher;
import com.teamboard.common.id.IdGenerator;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.MfaState;
import com.teamboard.user.domain.User;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.transaction.support.TransactionOperations;

/** Creates the verified demo accounts (one with MFA enabled). */
public class DemoAccountSeeder {

  private final UserRepository users;
  private final PasswordHasher hasher;
  private final TransactionOperations transactions;
  private final IdGenerator ids;
  private final Clock clock;
  private final DemoDataProperties properties;

  public DemoAccountSeeder(
      UserRepository users,
      PasswordHasher hasher,
      TransactionOperations transactions,
      IdGenerator ids,
      Clock clock,
      DemoDataProperties properties) {
    this.users = users;
    this.hasher = hasher;
    this.transactions = transactions;
    this.ids = ids;
    this.clock = clock;
    this.properties = properties;
  }

  /** Whether the demo accounts already exist (the seeder then does nothing). */
  public boolean alreadySeeded() {
    Boolean seeded =
        transactions.execute(
            status -> users.findByEmail(new EmailAddress(DemoAccounts.SUPER_ADMIN)).isPresent());
    return Boolean.TRUE.equals(seeded);
  }

  /** Creates every account; returns their ids by email. */
  public Map<String, UUID> createAccounts() {
    String passwordHash = hasher.hash(properties.password());
    Instant now = clock.instant();
    Map<String, UUID> created = new LinkedHashMap<>();
    transactions.executeWithoutResult(status -> {
      for (DemoAccounts.Account account : DemoAccounts.ALL) {
        User user = verifiedUser(account, passwordHash, now);
        users.add(user);
        created.put(account.email(), user.id());
      }
    });
    return created;
  }

  private User verifiedUser(DemoAccounts.Account account, String passwordHash, Instant now) {
    User user =
        User.register(
                ids.newId(), new EmailAddress(account.email()), account.name(), passwordHash, now)
            .verifyEmail(now);
    if (!account.mfa()) {
      return user;
    }
    return user.withMfa(
        new MfaState(Optional.of(properties.mfaSecret()), true, OptionalLong.empty()));
  }
}
