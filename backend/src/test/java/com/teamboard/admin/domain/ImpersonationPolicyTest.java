package com.teamboard.admin.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ImpersonationPolicyTest {

  private final UUID admin = UUID.randomUUID();

  @Test
  void shouldAllowAnOrdinaryUser() {
    assertThat(ImpersonationPolicy.check(admin, UUID.randomUUID(), false)).isEmpty();
  }

  @Test
  void shouldRefuseOneself_andOtherSuperAdmins() {
    assertThat(ImpersonationPolicy.check(admin, admin, true))
        .get()
        .extracting(ImpersonationNotAllowedException::code)
        .isEqualTo("cannot-impersonate-self");
    assertThat(ImpersonationPolicy.check(admin, UUID.randomUUID(), true))
        .get()
        .extracting(ImpersonationNotAllowedException::reason)
        .isEqualTo(ImpersonationNotAllowedException.Reason.SUPER_ADMIN);
  }
}
