package com.teamboard.membership.application;

import com.teamboard.membership.domain.Membership;
import com.teamboard.membership.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/** Persistence port for memberships. Every lookup names the org explicitly. */
public interface MembershipRepository {

  /** The role of {@code userId} in {@code orgId}, if they are a member. */
  Optional<Role> findRole(UUID orgId, UUID userId);

  /**
   * The roles of those {@code userIds} who are members of {@code orgId}, row-locked until the
   * transaction ends. Rows are locked in user-id order, so two transactions locking the same pair
   * cannot deadlock.
   */
  Map<UUID, Role> findRolesForUpdate(UUID orgId, Collection<UUID> userIds);

  /** Every member of {@code orgId}, rows locked until the transaction ends. */
  List<UUID> findMemberIdsForUpdate(UUID orgId);

  void add(Membership membership);

  /** Sets the role of an existing membership; executed immediately, in call order. */
  void changeRole(UUID orgId, UUID userId, Role role);

  /** Deletes a membership; tasks assigned to the user become unassigned (foreign key). */
  void remove(UUID orgId, UUID userId);

  /** Members of {@code orgId} with their names, ordered by join time. */
  Page<MemberView> findMembers(UUID orgId, Pageable pageable);

  /** One member of {@code orgId} with their name. */
  Optional<MemberView> findMember(UUID orgId, UUID userId);
}
