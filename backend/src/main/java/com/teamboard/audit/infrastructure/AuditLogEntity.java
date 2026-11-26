package com.teamboard.audit.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * JPA mapping of {@code audit_log}. {@link Immutable}: Hibernate never issues an UPDATE for it, and
 * the database would refuse one anyway (no grant, plus a trigger). Not a {@code TenantScopedEntity}
 * because platform entries have no org; RLS scopes reads to the bound org instead.
 */
@Entity
@Immutable
@Table(name = "audit_log")
public class AuditLogEntity {

  @Id private UUID id;

  @Column(name = "org_id", updatable = false)
  private UUID orgId;

  @Column(name = "actor_user_id", updatable = false)
  private UUID actorUserId;

  @Column(name = "actor_api_key_id", updatable = false)
  private UUID actorApiKeyId;

  @Column(name = "impersonator_id", updatable = false)
  private UUID impersonatorId;

  @Column(nullable = false, updatable = false, length = 64)
  private String action;

  @Column(name = "resource_type", updatable = false, length = 64)
  private String resourceType;

  @Column(name = "resource_id", updatable = false, length = 64)
  private String resourceId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, updatable = false, columnDefinition = "jsonb")
  private Map<String, String> metadata;

  @Column(name = "ip", updatable = false, length = 45)
  private String ipAddress;

  @Column(name = "user_agent", updatable = false, length = 255)
  private String userAgent;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected AuditLogEntity() {
    // Required by JPA.
  }

  AuditLogEntity(UUID id, String action, Instant createdAt) {
    this.id = id;
    this.action = action;
    this.createdAt = createdAt;
  }

  void actors(UUID org, UUID user, UUID apiKey, UUID impersonator) {
    this.orgId = org;
    this.actorUserId = user;
    this.actorApiKeyId = apiKey;
    this.impersonatorId = impersonator;
  }

  void details(String type, String targetId, Map<String, String> facts) {
    this.resourceType = type;
    this.resourceId = targetId;
    this.metadata = Map.copyOf(facts);
  }

  void origin(String ip, String agent) {
    this.ipAddress = ip;
    this.userAgent = agent;
  }

  UUID getId() {
    return id;
  }

  UUID getOrgId() {
    return orgId;
  }

  UUID getActorUserId() {
    return actorUserId;
  }

  UUID getActorApiKeyId() {
    return actorApiKeyId;
  }

  UUID getImpersonatorId() {
    return impersonatorId;
  }

  String getAction() {
    return action;
  }

  String getResourceType() {
    return resourceType;
  }

  String getResourceId() {
    return resourceId;
  }

  Map<String, String> getMetadata() {
    return Map.copyOf(metadata);
  }

  String getIpAddress() {
    return ipAddress;
  }

  String getUserAgent() {
    return userAgent;
  }

  Instant getCreatedAt() {
    return createdAt;
  }
}
