package com.teamboard.membership.infrastructure;

import com.teamboard.membership.domain.Role;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code memberships}. Deliberately no {@code findById}. */
interface MembershipJpaRepository extends Repository<MembershipEntity, UUID> {

  String MEMBER_COLUMNS =
      "select m.user_id as userId, u.name as name, u.email as email, m.role as role,"
          + " m.joined_at as joinedAt"
          + " from memberships m join users u on u.id = m.user_id";

  @Query("select m.role from MembershipEntity m where m.orgId = :orgId and m.userId = :userId")
  Optional<Role> findRole(UUID orgId, UUID userId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select m from MembershipEntity m where m.orgId = :orgId and m.userId in :userIds"
          + " order by m.userId")
  List<MembershipEntity> findAllForUpdate(UUID orgId, Collection<UUID> userIds);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select m from MembershipEntity m where m.orgId = :orgId order by m.userId")
  List<MembershipEntity> findAllOfOrgForUpdate(UUID orgId);

  /** A bulk statement, so it runs at once and in call order (the one-OWNER index needs that). */
  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      "update MembershipEntity m set m.role = :role"
          + " where m.orgId = :orgId and m.userId = :userId")
  int updateRole(UUID orgId, UUID userId, Role role);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from MembershipEntity m where m.orgId = :orgId and m.userId = :userId")
  int deleteMember(UUID orgId, UUID userId);

  /** Joins {@code users} natively: the user feature's entity is private to it. */
  @Query(
      value =
          MEMBER_COLUMNS
              + " where m.org_id = :orgId and u.deleted_at is null order by m.joined_at, m.id",
      countQuery = "select count(*) from memberships m where m.org_id = :orgId",
      nativeQuery = true)
  Page<MemberRow> findMembers(UUID orgId, Pageable pageable);

  @Query(
      value = MEMBER_COLUMNS + " where m.org_id = :orgId and m.user_id = :userId",
      nativeQuery = true)
  Optional<MemberRow> findMember(UUID orgId, UUID userId);

  /** Projection of {@link #findMembers} and {@link #findMember}. */
  interface MemberRow {
    UUID getUserId();

    String getName();

    String getEmail();

    String getRole();

    Instant getJoinedAt();
  }
}
