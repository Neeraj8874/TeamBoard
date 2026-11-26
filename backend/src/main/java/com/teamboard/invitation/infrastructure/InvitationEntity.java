package com.teamboard.invitation.infrastructure;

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

/** JPA mapping of {@code invitations}. Only the outcome columns are ever updated. */
@Entity
@Table(name = "invitations")
public class InvitationEntity extends TenantScopedEntity {

  @Id private UUID id;

  @Column(nullable = false, updatable = false, length = 254)
  private String email;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, updatable = false, length = 16)
  private Role role;

  @Column(name = "token_hash", nullable = false, updatable = false, length = 64)
  private String tokenHash;

  @Column(name = "invited_by", nullable = false, updatable = false)
  private UUID invitedBy;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "expires_at", nullable = false, updatable = false)
  private Instant expiresAt;

  @Column(name = "accepted_at")
  private Instant acceptedAt;

  @Column(name = "accepted_by")
  private UUID acceptedBy;

  @Column(name = "revoked_at")
  private Instant revokedAt;

  protected InvitationEntity() {
    // Required by JPA.
  }

  InvitationEntity(UUID id, UUID orgId, String email, Role role, String tokenHash) {
    super(orgId);
    this.id = id;
    this.email = email;
    this.role = role;
    this.tokenHash = tokenHash;
  }

  void issued(UUID inviter, Instant created, Instant expiry) {
    this.invitedBy = inviter;
    this.createdAt = created;
    this.expiresAt = expiry;
  }

  void outcome(Instant accepted, UUID acceptor, Instant revoked) {
    this.acceptedAt = accepted;
    this.acceptedBy = acceptor;
    this.revokedAt = revoked;
  }

  UUID getId() {
    return id;
  }

  String getEmail() {
    return email;
  }

  Role getRole() {
    return role;
  }

  String getTokenHash() {
    return tokenHash;
  }

  UUID getInvitedBy() {
    return invitedBy;
  }

  Instant getCreatedAt() {
    return createdAt;
  }

  Instant getExpiresAt() {
    return expiresAt;
  }

  Instant getAcceptedAt() {
    return acceptedAt;
  }

  UUID getAcceptedBy() {
    return acceptedBy;
  }

  Instant getRevokedAt() {
    return revokedAt;
  }
}
