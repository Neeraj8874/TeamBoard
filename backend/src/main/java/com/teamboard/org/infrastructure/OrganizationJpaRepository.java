package com.teamboard.org.infrastructure;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Spring Data access to {@code organizations}. */
interface OrganizationJpaRepository extends Repository<OrganizationEntity, UUID> {

  Optional<OrganizationEntity> findById(UUID id);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("delete from OrganizationEntity o where o.id = :id")
  int deleteOrganization(UUID id);

  /** Joins {@code memberships} natively: the membership entity is private to its feature. */
  @Query(
      value =
          "select o.id as id, o.name as name, o.slug as slug, o.owner_id as ownerId,"
              + " o.created_at as createdAt, m.role as memberRole from organizations o"
              + " join memberships m on m.org_id = o.id"
              + " where m.user_id = :userId order by o.name, o.id",
      countQuery = "select count(*) from memberships m where m.user_id = :userId",
      nativeQuery = true)
  Page<OrganizationRow> findAllOf(UUID userId, Pageable pageable);

  /** Projection of {@link #findAllOf}. */
  interface OrganizationRow {
    UUID getId();

    String getName();

    String getSlug();

    UUID getOwnerId();

    Instant getCreatedAt();

    String getMemberRole();
  }
}
