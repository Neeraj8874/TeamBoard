package com.teamboard.invitation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teamboard.membership.domain.Role;
import com.teamboard.user.domain.EmailAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InvitationTest {

  private static final Instant SENT = Instant.parse("2026-11-01T10:00:00Z");
  private static final Instant EXPIRY = SENT.plus(Duration.ofHours(72));

  @Test
  void shouldBePendingUntilTheExpiryInstant_thenExpired() {
    Invitation invitation = invitation(Role.MEMBER);

    assertThat(invitation.statusAt(EXPIRY.minusMillis(1))).isEqualTo(InvitationStatus.PENDING);
    assertThat(invitation.statusAt(EXPIRY)).isEqualTo(InvitationStatus.EXPIRED);
    assertThat(invitation.isPendingAt(EXPIRY)).isFalse();
  }

  @Test
  void shouldStayAcceptedOrRevoked_evenAfterExpiry() {
    UUID user = UUID.randomUUID();
    Invitation accepted = invitation(Role.VIEWER).acceptedBy(user, SENT.plusSeconds(5));
    Invitation revoked = invitation(Role.VIEWER).revoked(SENT.plusSeconds(5));

    assertThat(accepted.statusAt(EXPIRY.plusSeconds(1))).isEqualTo(InvitationStatus.ACCEPTED);
    assertThat(accepted.acceptedBy()).contains(user);
    assertThat(revoked.statusAt(SENT.plusSeconds(6))).isEqualTo(InvitationStatus.REVOKED);
    assertThat(revoked.isPendingAt(SENT.plusSeconds(6))).isFalse();
  }

  @Test
  void shouldNeverOfferTheOwnerRole() {
    assertThatThrownBy(() -> invitation(Role.OWNER)).isInstanceOf(IllegalArgumentException.class);
  }

  private static Invitation invitation(Role role) {
    return new Invitation(
        UUID.randomUUID(),
        UUID.randomUUID(),
        new EmailAddress("Bob@Example.com"),
        role,
        "a".repeat(64),
        UUID.randomUUID(),
        SENT,
        EXPIRY,
        Optional.empty(),
        Optional.empty(),
        Optional.empty());
  }
}
