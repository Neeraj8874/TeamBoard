package com.teamboard.membership.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.common.id.IdGenerator;
import com.teamboard.membership.domain.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class MembershipRegistryTest {

  private final MembershipRepository memberships = mock(MembershipRepository.class);
  private final MembershipRoleCache cache = mock(MembershipRoleCache.class);
  private final IdGenerator ids = mock(IdGenerator.class);
  private final MembershipRegistry registry =
      new MembershipRegistry(memberships, cache, ids, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
  private final UUID org = UUID.randomUUID();
  private final UUID user = UUID.randomUUID();

  @BeforeEach
  void startTransactionSynchronization() {
    TransactionSynchronizationManager.initSynchronization();
    when(ids.newId()).thenReturn(UUID.randomUUID());
  }

  @AfterEach
  void clearTransactionSynchronization() {
    TransactionSynchronizationManager.clearSynchronization();
  }

  @Test
  void shouldEvictNow_andAgainWhenTheTransactionCompletes() {
    registry.changeRole(org, user, Role.VIEWER);
    verify(cache, times(1)).evict(org, user);

    completeTransaction();

    verify(cache, times(2)).evict(org, user);
    verify(cache, never()).put(any(), any(), any());
  }

  @Test
  void shouldNeverCacheARoleBeforeCommit_whenAddingOrRemoving() {
    registry.addMember(org, user, Role.MEMBER);
    registry.remove(org, user);
    completeTransaction();

    verify(memberships).remove(org, user);
    verify(cache, times(4)).evict(org, user);
    verify(cache, never()).put(any(), any(), any());
  }

  private static void completeTransaction() {
    for (TransactionSynchronization synchronization :
        TransactionSynchronizationManager.getSynchronizations()) {
      synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
    }
  }
}
