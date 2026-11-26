package com.teamboard.user.infrastructure;

import com.teamboard.user.application.UserNotFoundException;
import com.teamboard.user.application.UserRepository;
import com.teamboard.user.domain.EmailAddress;
import com.teamboard.user.domain.MfaState;
import com.teamboard.user.domain.User;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** JPA implementation of the {@link UserRepository} port. */
@Component
class UserRepositoryAdapter implements UserRepository {

  private final UserJpaRepository jpa;
  private final EntityManager entityManager;
  private final Clock clock;

  UserRepositoryAdapter(UserJpaRepository jpa, EntityManager entityManager, Clock clock) {
    this.jpa = jpa;
    this.entityManager = entityManager;
    this.clock = clock;
  }

  @Override
  public Optional<User> findById(UUID id) {
    return jpa.findActiveById(id).map(UserRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<User> findByEmail(EmailAddress email) {
    return jpa.findActiveByEmail(email.value()).map(UserRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<User> findByIdForUpdate(UUID id) {
    return jpa.findActiveByIdForUpdate(id).map(UserRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<User> findByEmailForUpdate(EmailAddress email) {
    return jpa.findActiveByEmailForUpdate(email.value()).map(UserRepositoryAdapter::toDomain);
  }

  @Override
  public void add(User user) {
    UserEntity entity = new UserEntity(user.id(), user.createdAt());
    copyState(user, entity);
    entityManager.persist(entity);
  }

  @Override
  public void update(User user) {
    UserEntity entity = jpa.findActiveById(user.id()).orElseThrow(UserNotFoundException::new);
    copyState(user, entity);
  }

  private void copyState(User user, UserEntity entity) {
    entity.setEmail(user.email().value());
    entity.setName(user.name());
    entity.setPasswordHash(user.passwordHash().orElse(null));
    entity.setEmailVerifiedAt(user.emailVerifiedAt().orElse(null));
    entity.setFailedLoginCount(user.failedLoginCount());
    entity.setLockedUntil(user.lockedUntil().orElse(null));
    entity.setMfaEnabled(user.mfa().enabled());
    entity.setMfaSecret(user.mfa().secret().orElse(null));
    entity.setMfaLastUsedStep(
        user.mfa().lastUsedStep().isPresent() ? user.mfa().lastUsedStep().getAsLong() : null);
    entity.setUpdatedAt(Instant.now(clock));
  }

  private static User toDomain(UserEntity entity) {
    return new User(
        entity.getId(),
        new EmailAddress(entity.getEmail()),
        entity.getName(),
        Optional.ofNullable(entity.getPasswordHash()),
        Optional.ofNullable(entity.getEmailVerifiedAt()),
        entity.getFailedLoginCount(),
        Optional.ofNullable(entity.getLockedUntil()),
        entity.getCreatedAt(),
        mfaOf(entity));
  }

  private static MfaState mfaOf(UserEntity entity) {
    Long step = entity.getMfaLastUsedStep();
    return new MfaState(
        Optional.ofNullable(entity.getMfaSecret()),
        entity.isMfaEnabled(),
        step == null ? OptionalLong.empty() : OptionalLong.of(step));
  }
}
