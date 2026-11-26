package com.teamboard.common.persistence;

import com.teamboard.common.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Prepares every new transaction for tenant isolation, before any query runs:
 *
 * <ol>
 *   <li>{@code set_config('app.current_org_id', <org>, true)} and {@code app.current_user_id}:
 *       transaction-local settings that the PostgreSQL RLS policies read. {@code is_local = true}
 *       means they vanish at commit/rollback, so a pooled connection never carries one request's
 *       tenant into the next.
 *   <li>The Hibernate tenant filter, when a tenant is bound.
 * </ol>
 *
 * <p>Doing this in the transaction manager (rather than an aspect) covers every way a transaction
 * starts: {@code @Transactional}, {@code TransactionTemplate}, {@code REQUIRES_NEW}.
 */
public class TenantAwareTransactionManager extends JpaTransactionManager {

  private static final long serialVersionUID = 1L;
  private static final String SET_SESSION_CONTEXT =
      "select set_config('app.current_org_id', ?1, true), set_config('app.current_user_id', ?2, true)";
  private static final String NONE = "";

  public TenantAwareTransactionManager(EntityManagerFactory entityManagerFactory) {
    super(entityManagerFactory);
  }

  @Override
  protected void doBegin(Object transaction, TransactionDefinition definition) {
    super.doBegin(transaction, definition);
    Optional<UUID> orgId = TenantContext.currentOrgId();
    Optional<UUID> userId = currentUserId();
    if (orgId.isEmpty() && userId.isEmpty()) {
      return;
    }
    @SuppressWarnings("PMD.CloseResource") // Transaction-bound; see currentEntityManager().
    EntityManager entityManager = currentEntityManager();
    entityManager
        .createNativeQuery(SET_SESSION_CONTEXT)
        .setParameter(1, orgId.map(UUID::toString).orElse(NONE))
        .setParameter(2, userId.map(UUID::toString).orElse(NONE))
        .getSingleResult();
    orgId.ifPresent(id ->
        entityManager
            .unwrap(Session.class)
            .enableFilter(TenantScopedEntity.TENANT_FILTER)
            .setParameter(TenantScopedEntity.ORG_ID_PARAMETER, id));
  }

  /** The transaction-bound EntityManager; JpaTransactionManager closes it when the tx ends. */
  private EntityManager currentEntityManager() {
    EntityManagerHolder holder =
        (EntityManagerHolder)
            TransactionSynchronizationManager.getResource(obtainEntityManagerFactory());
    if (holder == null) {
      throw new IllegalStateException("No EntityManager bound after transaction begin");
    }
    return holder.getEntityManager();
  }

  /** The authenticated user's id; access tokens use the user id as the principal name. */
  private static Optional<UUID> currentUserId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !authentication.isAuthenticated()) {
      return Optional.empty();
    }
    try {
      return Optional.of(UUID.fromString(authentication.getName()));
    } catch (IllegalArgumentException notAUserId) {
      return Optional.empty();
    }
  }
}
