package com.teamboard.audit.infrastructure;

import com.teamboard.audit.application.AuditLogReader;
import com.teamboard.audit.application.AuditRecorder;
import com.teamboard.audit.domain.AuditEntry;
import com.teamboard.audit.domain.AuditFilter;
import com.teamboard.common.audit.AuditTarget;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

/**
 * The audit log over JPA. Append and query only: there is no update or delete method, and the
 * entity is {@code @Immutable}.
 */
@Component
class AuditLogRepositoryAdapter implements AuditRecorder, AuditLogReader {

  private static final String CREATED_AT = "createdAt";

  private final EntityManager entityManager;

  AuditLogRepositoryAdapter(EntityManager entityManager) {
    this.entityManager = entityManager;
  }

  @Override
  public void append(AuditEntry entry) {
    AuditLogEntity entity = new AuditLogEntity(entry.id(), entry.action(), entry.createdAt());
    entity.actors(
        entry.orgId().orElse(null),
        entry.actorUserId().orElse(null),
        entry.actorApiKeyId().orElse(null),
        entry.impersonatorId().orElse(null));
    entity.details(
        entry.target().map(AuditTarget::type).orElse(null),
        entry.target().map(AuditTarget::id).orElse(null),
        entry.metadata());
    entity.origin(entry.ipAddress().orElse(null), entry.userAgent().orElse(null));
    entityManager.persist(entity);
  }

  @Override
  public Page<AuditEntry> search(Optional<UUID> orgId, AuditFilter filter, Pageable pageable) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<AuditLogEntity> query = cb.createQuery(AuditLogEntity.class);
    Root<AuditLogEntity> entry = query.from(AuditLogEntity.class);
    query
        .where(matching(cb, entry, orgId, filter))
        .orderBy(cb.desc(entry.get(CREATED_AT)), cb.desc(entry.get("id")));
    List<AuditEntry> content =
        entityManager
            .createQuery(query)
            .setFirstResult((int) pageable.getOffset())
            .setMaxResults(pageable.getPageSize())
            .getResultList()
            .stream()
            .map(AuditLogRepositoryAdapter::toDomain)
            .toList();
    return new PageImpl<>(content, pageable, count(orgId, filter));
  }

  private long count(Optional<UUID> orgId, AuditFilter filter) {
    CriteriaBuilder cb = entityManager.getCriteriaBuilder();
    CriteriaQuery<Long> query = cb.createQuery(Long.class);
    Root<AuditLogEntity> entry = query.from(AuditLogEntity.class);
    query.select(cb.count(entry)).where(matching(cb, entry, orgId, filter));
    return entityManager.createQuery(query).getSingleResult();
  }

  private static Predicate[] matching(
      CriteriaBuilder cb, Root<AuditLogEntity> entry, Optional<UUID> orgId, AuditFilter filter) {
    List<Predicate> predicates = new ArrayList<>();
    predicates.add(
        orgId
            .map(id -> cb.equal(entry.get("orgId"), id))
            .orElseGet(() -> cb.isNull(entry.get("orgId"))));
    filter.action().ifPresent(action -> predicates.add(cb.equal(entry.get("action"), action)));
    filter
        .actorUserId()
        .ifPresent(user -> predicates.add(cb.equal(entry.get("actorUserId"), user)));
    filter
        .resourceType()
        .ifPresent(type -> predicates.add(cb.equal(entry.get("resourceType"), type)));
    filter.resourceId().ifPresent(id -> predicates.add(cb.equal(entry.get("resourceId"), id)));
    filter
        .from()
        .ifPresent(from -> predicates.add(cb.greaterThanOrEqualTo(entry.get(CREATED_AT), from)));
    filter.to().ifPresent(to -> predicates.add(cb.lessThan(entry.get(CREATED_AT), to)));
    return predicates.toArray(Predicate[]::new);
  }

  private static AuditEntry toDomain(AuditLogEntity entity) {
    Optional<AuditTarget> target =
        Optional.ofNullable(entity.getResourceType())
            .map(type -> new AuditTarget(type, entity.getResourceId()));
    return new AuditEntry(
        entity.getId(),
        Optional.ofNullable(entity.getOrgId()),
        Optional.ofNullable(entity.getActorUserId()),
        Optional.ofNullable(entity.getActorApiKeyId()),
        Optional.ofNullable(entity.getImpersonatorId()),
        entity.getAction(),
        target,
        entity.getMetadata(),
        Optional.ofNullable(entity.getIpAddress()),
        Optional.ofNullable(entity.getUserAgent()),
        entity.getCreatedAt());
  }
}
