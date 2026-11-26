package com.teamboard.invitation.infrastructure;

import com.teamboard.invitation.application.InvitationRepository;
import com.teamboard.invitation.domain.Invitation;
import com.teamboard.user.domain.EmailAddress;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link InvitationRepository}. */
@Component
class InvitationRepositoryAdapter implements InvitationRepository {

  private final InvitationJpaRepository jpa;
  private final EntityManager entityManager;

  InvitationRepositoryAdapter(InvitationJpaRepository jpa, EntityManager entityManager) {
    this.jpa = jpa;
    this.entityManager = entityManager;
  }

  @Override
  public void add(Invitation invitation) {
    InvitationEntity entity =
        new InvitationEntity(
            invitation.id(),
            invitation.orgId(),
            invitation.email().value(),
            invitation.role(),
            invitation.tokenHash());
    entity.issued(invitation.invitedBy(), invitation.createdAt(), invitation.expiresAt());
    entityManager.persist(entity);
  }

  @Override
  public void update(Invitation invitation) {
    jpa.findByIdAndOrgId(invitation.id(), invitation.orgId())
        .orElseThrow(() -> new IllegalStateException("Invitation vanished: " + invitation.id()))
        .outcome(
            invitation.acceptedAt().orElse(null),
            invitation.acceptedBy().orElse(null),
            invitation.revokedAt().orElse(null));
  }

  @Override
  public Optional<Invitation> findByIdAndOrgIdForUpdate(UUID invitationId, UUID orgId) {
    return jpa.findByIdAndOrgId(invitationId, orgId).map(InvitationRepositoryAdapter::toDomain);
  }

  @Override
  public Optional<Invitation> findByTokenHashAndOrgIdForUpdate(String tokenHash, UUID orgId) {
    return jpa.findByTokenHashAndOrgId(tokenHash, orgId).map(InvitationRepositoryAdapter::toDomain);
  }

  @Override
  public Page<Invitation> findAllByOrgId(UUID orgId, Pageable pageable) {
    Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return jpa.findAllByOrgIdOrderByCreatedAtDescIdDesc(orgId, unsorted)
        .map(InvitationRepositoryAdapter::toDomain);
  }

  @Override
  public void revokeOutstanding(UUID orgId, EmailAddress email, Instant now) {
    jpa.revokeOutstanding(orgId, email.value(), now);
  }

  @Override
  public Optional<UUID> findOrgIdOfPendingToken(String tokenHash) {
    return jpa.findOrgIdOfPendingToken(tokenHash);
  }

  private static Invitation toDomain(InvitationEntity entity) {
    return new Invitation(
        entity.getId(),
        entity.getOrgId(),
        new EmailAddress(entity.getEmail()),
        entity.getRole(),
        entity.getTokenHash(),
        entity.getInvitedBy(),
        entity.getCreatedAt(),
        entity.getExpiresAt(),
        Optional.ofNullable(entity.getAcceptedAt()),
        Optional.ofNullable(entity.getAcceptedBy()),
        Optional.ofNullable(entity.getRevokedAt()));
  }
}
