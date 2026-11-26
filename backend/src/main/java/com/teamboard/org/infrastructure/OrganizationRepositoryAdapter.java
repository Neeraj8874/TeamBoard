package com.teamboard.org.infrastructure;

import com.teamboard.membership.application.OrgNotFoundException;
import com.teamboard.membership.domain.Role;
import com.teamboard.org.application.OrganizationMembershipView;
import com.teamboard.org.application.OrganizationRepository;
import com.teamboard.org.domain.Organization;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

/** JPA implementation of {@link OrganizationRepository}. */
@Component
class OrganizationRepositoryAdapter implements OrganizationRepository {

  private static final int ONE_ROW = 1;

  private final OrganizationJpaRepository jpa;
  private final EntityManager entityManager;
  private final Clock clock;

  OrganizationRepositoryAdapter(
      OrganizationJpaRepository jpa, EntityManager entityManager, Clock clock) {
    this.jpa = jpa;
    this.entityManager = entityManager;
    this.clock = clock;
  }

  @Override
  public void add(Organization organization) {
    OrganizationEntity entity =
        new OrganizationEntity(organization.id(), organization.slug(), organization.createdAt());
    entity.update(organization.name(), organization.ownerId(), organization.createdAt());
    entityManager.persist(entity);
  }

  @Override
  public void update(Organization organization) {
    jpa.findById(organization.id())
        .orElseThrow(OrgNotFoundException::new)
        .update(organization.name(), organization.ownerId(), clock.instant());
  }

  @Override
  public void delete(UUID orgId) {
    if (jpa.deleteOrganization(orgId) != ONE_ROW) {
      throw new OrgNotFoundException();
    }
  }

  @Override
  public Optional<Organization> findById(UUID orgId) {
    return jpa.findById(orgId).map(OrganizationRepositoryAdapter::toDomain);
  }

  @Override
  public Page<OrganizationMembershipView> findAllOf(UUID userId, Pageable pageable) {
    Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    return jpa.findAllOf(userId, unsorted)
        .map(row ->
            new OrganizationMembershipView(
                new Organization(
                    row.getId(),
                    row.getName(),
                    row.getSlug(),
                    row.getOwnerId(),
                    row.getCreatedAt()),
                Role.valueOf(row.getMemberRole())));
  }

  private static Organization toDomain(OrganizationEntity entity) {
    return new Organization(
        entity.getId(),
        entity.getName(),
        entity.getSlug(),
        entity.getOwnerId(),
        entity.getCreatedAt());
  }
}
