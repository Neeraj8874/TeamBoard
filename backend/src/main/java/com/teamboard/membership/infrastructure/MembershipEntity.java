package com.teamboard.membership.infrastructure;

import com.teamboard.common.persistence.TenantScopedEntity;
import com.teamboard.membership.domain.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** JPA mapping of {@code memberships}. */
@Entity
@Table(name = "memberships")
public class MembershipEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(name = "user_id", nullable = false, updatable = false)
  private UUID userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private Role role;

  @Column(name = "joined_at", nullable = false, updatable = false)
  private Instant joinedAt;

  protected MembershipEntity() {
    // Required by JPA.
  }

  MembershipEntity(UUID id, UUID orgId, UUID userId, Role role, Instant joinedAt) {
    super(orgId);
    this.id = id;
    this.userId = userId;
    this.role = role;
    this.joinedAt = joinedAt;
  }

  UUID getUserId() {
    return userId;
  }

  Role getRole() {
    return role;
  }
}
