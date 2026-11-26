package com.teamboard.membership.infrastructure;

import com.teamboard.membership.application.MemberView;
import com.teamboard.membership.application.MembershipRepository;
import com.teamboard.membership.domain.Membership;
import com.teamboard.membership.domain.Role;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link MembershipRepository}. */
@Component
class MembershipRepositoryAdapter implements MembershipRepository {

  private static final int ONE_ROW = 1;

  private final MembershipJpaRepository jpa;
  private final EntityManager entityManager;

  MembershipRepositoryAdapter(MembershipJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public Optional<Role> findRole(UUID orgId, UUID userId) {
    return jpa.findRole(orgId, userId);
  }

  @Override
  public Map<UUID, Role> findRolesForUpdate(UUID orgId, Collection<UUID> userIds) {
    return jpa.findAllForUpdate(orgId, userIds).stream()
        .collect(Collectors.toMap(MembershipEntity::getUserId, MembershipEntity::getRole));
  }

  @Override
  public List<UUID> findMemberIdsForUpdate(UUID orgId) {
    return jpa.findAllOfOrgForUpdate(orgId).stream().map(MembershipEntity::getUserId).toList();
  }

  @Override
  public void add(Membership membership) {
    entityManager.persist(
        new MembershipEntity(
            membership.id(),
            membership.orgId(),
            membership.userId(),
            membership.role(),
            membership.joinedAt()));
  }

  @Override
  public void changeRole(UUID orgId, UUID userId, Role role) {
    requireOneRow(jpa.updateRole(orgId, userId, role));
  }

  @Override
  public void remove(UUID orgId, UUID userId) {
    requireOneRow(jpa.deleteMember(orgId, userId));
  }

  @Override
  public Page<MemberView> findMembers(UUID orgId, Pageable pageable) {
    Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return jpa.findMembers(orgId, unsorted).map(MembershipRepositoryAdapter::toView);
  }

  @Override
  public Optional<MemberView> findMember(UUID orgId, UUID userId) {
    return jpa.findMember(orgId, userId).map(MembershipRepositoryAdapter::toView);
  }

  /** Callers lock the row first, so anything but one row means the invariant broke: fail loudly. */
  private static void requireOneRow(int affected) {
    if (affected != ONE_ROW) {
      throw new IllegalStateException("Expected to change one membership, changed " + affected);
    }
  }

  private static MemberView toView(MembershipJpaRepository.MemberRow row) {
    return new MemberView(
        row.getUserId(),
        row.getName(),
        row.getEmail(),
        Role.valueOf(row.getRole()),
        row.getJoinedAt());
  }
}
