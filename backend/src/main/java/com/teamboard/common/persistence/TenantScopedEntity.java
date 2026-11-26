package com.teamboard.common.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

/**
 * Base class of every tenant-owned entity: carries {@code org_id} and the Hibernate tenant filter.
 *
 * <p>The filter is enabled at the start of every transaction that runs inside a tenant (see {@link
 * TenantAwareTransactionManager}) and restricts every query to the current org. Hibernate filters
 * do not apply to loads by primary key ({@code find}, {@code findById}), which is why tenant
 * repositories expose only {@code findByIdAndOrgId} (ArchUnit-enforced). PostgreSQL RLS is the
 * third layer underneath.
 */
// Abstract so it can only be extended: a bare tenant row without a concrete entity is meaningless.
@SuppressWarnings("PMD.AbstractClassWithoutAbstractMethod")
@MappedSuperclass
@FilterDef(
    name = TenantScopedEntity.TENANT_FILTER,
    parameters = @ParamDef(name = TenantScopedEntity.ORG_ID_PARAMETER, type = UUID.class))
@Filter(name = TenantScopedEntity.TENANT_FILTER, condition = "org_id = :orgId")
public abstract class TenantScopedEntity {

  public static final String TENANT_FILTER = "tenantFilter";
  public static final String ORG_ID_PARAMETER = "orgId";

  @Column(name = "org_id", nullable = false, updatable = false)
  private UUID orgId;

  protected TenantScopedEntity() {
    // Required by JPA.
  }

  protected TenantScopedEntity(UUID orgId) {
    this.orgId = orgId;
  }

  public UUID getOrgId() {
    return orgId;
  }
}
