package com.teamboard.membership.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.teamboard.membership.domain.Role;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class MembershipLookupTest {

  private final MembershipRepository repository = mock(MembershipRepository.class);
  private final MembershipRoleCache cache = mock(MembershipRoleCache.class);
  private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
  private final MembershipLookup lookup = new MembershipLookup(repository, cache, transactions);
  private final UUID org = UUID.randomUUID();
  private final UUID user = UUID.randomUUID();

  @Test
  void shouldServeFromCache_withoutTouchingTheDatabase() {
    when(cache.get(org, user)).thenReturn(Optional.of(Optional.of(Role.MEMBER)));

    assertThat(lookup.roleOf(org, user)).contains(Role.MEMBER);

    verify(repository, never()).findRole(any(), any());
  }

  @Test
  void shouldCacheNonMembership_too() {
    when(cache.get(org, user)).thenReturn(Optional.empty());
    when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(repository.findRole(org, user)).thenReturn(Optional.empty());

    assertThat(lookup.isMember(org, user)).isFalse();

    verify(cache).put(org, user, Optional.empty());
  }
}
