package com.teamboard.invitation.api;

import static com.teamboard.support.Problems.problemType;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.common.crypto.TokenHashing;
import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.MailpitClient;
import com.teamboard.support.OrgTestClient;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

class InvitationIT extends AbstractIntegrationTest {

  private static final String INVITATION_SUBJECT = "You have been invited";

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private OrgTestClient orgs;
  private String ownerToken;
  private UUID orgId;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    orgs = new OrgTestClient(mockMvc);
    ownerToken = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    orgId = orgs.createOrg(ownerToken, "Inviting Org");
  }

  @Test
  void shouldJoinWithTheInvitedRole_whenTheVerifiedEmailMatches() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    UUID invitationId = orgs.invite(ownerToken, orgId, invitee.email(), "ADMIN");
    String token = invitationTokenFor(invitee.email());
    String inviteeToken = auth.loginOk(invitee).accessToken();

    accept(inviteeToken, token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.orgId").value(orgId.toString()))
        .andExpect(jsonPath("$.role").value("ADMIN"));

    orgs.call(inviteeToken, HttpMethod.GET, "/api/orgs/" + orgId + "/me/permissions", null)
        .andExpect(jsonPath("$.role").value("ADMIN"));
    orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/invitations", null)
        .andExpect(jsonPath("$.content[0].id").value(invitationId.toString()))
        .andExpect(jsonPath("$.content[0].status").value("ACCEPTED"));
  }

  @Test
  void shouldEmailTheTokenInALinkFragment_andStoreOnlyItsHash() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    UUID invitationId = orgs.invite(ownerToken, orgId, email, "MEMBER");

    MailpitClient.Mail mail = MAILBOX.awaitMessage(email, INVITATION_SUBJECT);
    String token = MailpitClient.tokenIn(mail);

    assertThat(mail.text())
        .contains("/invitations/accept#token=" + token)
        .contains("\"Inviting Org\"")
        .contains("as MEMBER")
        .contains("72 hours");
    String stored =
        orgs.ownerJdbc()
            .queryForObject(
                "select token_hash from invitations where id = ?", String.class, invitationId);
    assertThat(stored).isEqualTo(TokenHashing.sha256Hex(token)).doesNotContain(token);
    assertThat(
            orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/invitations", null)
                .andReturn()
                .getResponse()
                .getContentAsString())
        .doesNotContain(token)
        .doesNotContain(stored);
  }

  @Test
  void shouldMatchTheInvitedEmail_caseInsensitively() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    orgs.invite(ownerToken, orgId, invitee.email().toUpperCase(Locale.ROOT), "VIEWER");

    accept(auth.loginOk(invitee).accessToken(), invitationTokenFor(invitee.email()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("VIEWER"));
  }

  @Test
  void shouldAcceptOnlyOnce() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    orgs.invite(ownerToken, orgId, invitee.email(), "MEMBER");
    String token = invitationTokenFor(invitee.email());
    String inviteeToken = auth.loginOk(invitee).accessToken();
    accept(inviteeToken, token).andExpect(status().isOk());

    accept(inviteeToken, token)
        .andExpect(status().isBadRequest())
        .andExpect(problemType("invalid-invitation"));
  }

  @Test
  void shouldRefuseAnotherAccount_withoutRevealingTheInvitedAddress() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    orgs.invite(ownerToken, orgId, invitee.email(), "MEMBER");
    String token = invitationTokenFor(invitee.email());
    String someoneElse = auth.loginOk(auth.registerVerifiedUser()).accessToken();

    String body =
        accept(someoneElse, token)
            .andExpect(status().isForbidden())
            .andExpect(problemType("invitation-email-mismatch"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(body).doesNotContain(invitee.email());
    orgs.call(someoneElse, HttpMethod.GET, "/api/orgs/" + orgId, null)
        .andExpect(status().isNotFound());
    accept(auth.loginOk(invitee).accessToken(), token).andExpect(status().isOk());
  }

  @Test
  void shouldRefuseAnUnverifiedAccount_evenWithTheInvitedEmail() throws Exception {
    String email = AuthTestClient.uniqueEmail();
    auth.signUp(email, AuthTestClient.STRONG_PASSWORD, "Unverified")
        .andExpect(status().isAccepted());
    orgs.invite(ownerToken, orgId, email, "MEMBER");
    String token = invitationTokenFor(email);
    String unverified =
        auth.loginOk(new AuthTestClient.TestUser(email, AuthTestClient.STRONG_PASSWORD))
            .accessToken();

    accept(unverified, token)
        .andExpect(status().isForbidden())
        .andExpect(problemType("email-not-verified"));
  }

  @Test
  void shouldRejectExpiredRevokedAndUnknownTokens_identically() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    String inviteeToken = auth.loginOk(invitee).accessToken();
    UUID expired = orgs.invite(ownerToken, orgId, invitee.email(), "MEMBER");
    String expiredToken = invitationTokenFor(invitee.email());
    orgs.ownerJdbc()
        .update(
            "update invitations set created_at = now() - interval '4 days',"
                + " expires_at = now() - interval '1 day' where id = ?",
            expired);

    accept(inviteeToken, expiredToken).andExpect(problemType("invalid-invitation"));
    accept(inviteeToken, "no-such-token").andExpect(problemType("invalid-invitation"));

    String other = AuthTestClient.uniqueEmail();
    UUID revoked = orgs.invite(ownerToken, orgId, other, "MEMBER");
    String revokedToken = invitationTokenFor(other);
    orgs.call(ownerToken, HttpMethod.DELETE, "/api/orgs/" + orgId + "/invitations/" + revoked, null)
        .andExpect(status().isNoContent());
    accept(inviteeToken, revokedToken)
        .andExpect(status().isBadRequest())
        .andExpect(problemType("invalid-invitation"));
  }

  @Test
  void shouldSupersedeTheEarlierLink_whenTheSameAddressIsInvitedAgain() throws Exception {
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    orgs.invite(ownerToken, orgId, invitee.email(), "VIEWER");
    String first = invitationTokenFor(invitee.email());
    orgs.invite(ownerToken, orgId, invitee.email(), "MEMBER");
    String second =
        MailpitClient.tokenIn(
            MAILBOX.awaitMessagesTo(invitee.email(), 3).stream()
                .filter(mail -> mail.subject().contains(INVITATION_SUBJECT))
                .findFirst()
                .orElseThrow());
    String inviteeToken = auth.loginOk(invitee).accessToken();

    assertThat(second).isNotEqualTo(first);
    accept(inviteeToken, first).andExpect(problemType("invalid-invitation"));
    accept(inviteeToken, second).andExpect(jsonPath("$.role").value("MEMBER"));
  }

  @Test
  void shouldApplyTheRoleAssignmentRules_toInvitations() throws Exception {
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    orgs.addMember(orgId, admin.email(), "ADMIN");
    String adminToken = auth.loginOk(admin).accessToken();

    invite(adminToken, "ADMIN")
        .andExpect(status().isForbidden())
        .andExpect(problemType("role-not-assignable"));
    invite(ownerToken, "OWNER")
        .andExpect(status().isForbidden())
        .andExpect(problemType("owner-requires-transfer"));
    invite(adminToken, "MEMBER").andExpect(status().isCreated());
    invite(ownerToken, "ADMIN").andExpect(status().isCreated());
  }

  @Test
  void shouldRefuseToInviteAnExistingMember() throws Exception {
    AuthTestClient.TestUser member = auth.registerVerifiedUser();
    orgs.addMember(orgId, member.email(), "MEMBER");

    orgs.call(
            ownerToken,
            HttpMethod.POST,
            "/api/orgs/" + orgId + "/invitations",
            Map.of("email", member.email(), "role", "VIEWER"))
        .andExpect(status().isConflict())
        .andExpect(problemType("already-member"));
  }

  @Test
  void shouldNotLetAnAdminRevokeAnAdminInvitation_norAnyoneRevokeAnAcceptedOne() throws Exception {
    AuthTestClient.TestUser admin = auth.registerVerifiedUser();
    orgs.addMember(orgId, admin.email(), "ADMIN");
    String adminToken = auth.loginOk(admin).accessToken();
    UUID adminInvitation = orgs.invite(ownerToken, orgId, AuthTestClient.uniqueEmail(), "ADMIN");
    AuthTestClient.TestUser invitee = auth.registerVerifiedUser();
    UUID accepted = orgs.invite(ownerToken, orgId, invitee.email(), "MEMBER");
    accept(auth.loginOk(invitee).accessToken(), invitationTokenFor(invitee.email()))
        .andExpect(status().isOk());

    revoke(adminToken, adminInvitation)
        .andExpect(status().isForbidden())
        .andExpect(problemType("role-not-assignable"));
    revoke(ownerToken, accepted)
        .andExpect(status().isConflict())
        .andExpect(problemType("invitation-not-pending"));
  }

  @Test
  void shouldNotRevealOrRevokeAnotherOrgsInvitation() throws Exception {
    String strangerToken = auth.loginOk(auth.registerVerifiedUser()).accessToken();
    UUID strangerOrg = orgs.createOrg(strangerToken, "Stranger Org");
    UUID foreign = orgs.invite(strangerToken, strangerOrg, AuthTestClient.uniqueEmail(), "MEMBER");

    revoke(ownerToken, foreign)
        .andExpect(status().isNotFound())
        .andExpect(problemType("invitation-not-found"));
    orgs.call(ownerToken, HttpMethod.GET, "/api/orgs/" + orgId + "/invitations", null)
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void shouldRateLimitInvitationsPerInviter() throws Exception {
    int status = 0;
    int sent = 0;
    while (sent < 31 && status != 429) {
      status = invite(ownerToken, "MEMBER").andReturn().getResponse().getStatus();
      sent++;
    }

    assertThat(sent).isEqualTo(31);
    assertThat(status).isEqualTo(429);
  }

  @Test
  void shouldRequireAuthentication_toAccept() throws Exception {
    auth.postJson("/api/invitations/accept", Map.of("token", "anything"))
        .andExpect(status().isUnauthorized());
  }

  private ResultActions invite(String token, String role) throws Exception {
    return orgs.call(
        token,
        HttpMethod.POST,
        "/api/orgs/" + orgId + "/invitations",
        Map.of("email", AuthTestClient.uniqueEmail(), "role", role));
  }

  private ResultActions revoke(String token, UUID invitationId) throws Exception {
    return orgs.call(
        token, HttpMethod.DELETE, "/api/orgs/" + orgId + "/invitations/" + invitationId, null);
  }

  private ResultActions accept(String token, String invitationToken) throws Exception {
    return orgs.call(
        token, HttpMethod.POST, "/api/invitations/accept", Map.of("token", invitationToken));
  }

  private static String invitationTokenFor(String email) {
    return MailpitClient.tokenIn(
        MAILBOX.awaitMessage(email.toLowerCase(Locale.ROOT), INVITATION_SUBJECT));
  }
}
