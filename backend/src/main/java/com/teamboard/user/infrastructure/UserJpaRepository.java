package com.teamboard.user.infrastructure;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code users}; only {@link UserRepositoryAdapter} uses it. */
interface UserJpaRepository extends Repository<UserEntity, UUID> {

  @Query("select u from UserEntity u where u.id = :id and u.deletedAt is null")
  Optional<UserEntity> findActiveById(UUID id);

  @Query("select u from UserEntity u where u.email = :email and u.deletedAt is null")
  Optional<UserEntity> findActiveByEmail(String email);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from UserEntity u where u.id = :id and u.deletedAt is null")
  Optional<UserEntity> findActiveByIdForUpdate(UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select u from UserEntity u where u.email = :email and u.deletedAt is null")
  Optional<UserEntity> findActiveByEmailForUpdate(String email);

  @Query("select u.superAdmin from UserEntity u where u.id = :id and u.deletedAt is null")
  Optional<Boolean> findSuperAdminFlag(UUID id);

  /**
   * {@code pattern} is a LIKE pattern whose wildcards in user input are escaped with {@code \\}.
   */
  @Query(
      value =
          "select u from UserEntity u where u.deletedAt is null"
              + " and u.email like :pattern escape '\\' order by u.email, u.id",
      countQuery =
          "select count(u) from UserEntity u where u.deletedAt is null"
              + " and u.email like :pattern escape '\\'")
  Page<UserEntity> searchActiveByEmail(String pattern, Pageable pageable);

  UserEntity save(UserEntity entity);
}
