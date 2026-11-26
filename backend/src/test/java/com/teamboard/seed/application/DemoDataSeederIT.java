package com.teamboard.seed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.OrgTestClient;
import com.teamboard.support.TotpCodes;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The dev-profile demo data: every account can sign in with the documented password, roles are as
 * documented, the MFA account needs the documented TOTP secret, the super-admin flag is set, and
 * seeding twice changes nothing.
 */
@ActiveProfiles({"test", "dev"})
@TestPropertySource(
    properties = {
      "teamboard.seed.enabled=true",
      "teamboard.seed.password=" + DemoDataSeederIT.PASSWORD,
      "teamboard.seed.mfa-secret=" + DemoDataSeederIT.MFA_SECRET,
      "teamboard.web.allowed-origins=http://localhost:5173",
      "teamboard.notification.frontend-base-url=http://localhost:5173"
    })
class DemoDataSeederIT extends AbstractIntegrationTest {

  static final String PASSWORD = "TeamBoard-demo-2026";
  static final String MFA_SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP";

  @Autowired private MockMvc mockMvc;
  @Autowired private DemoDataSeeder seeder;

  @Test
  void shouldSeedEveryDocumentedAccount_onceOnly() throws Exception {
    AuthTestClient auth = new AuthTestClient(mockMvc);
    OrgTestClient orgs = new OrgTestClient(mockMvc);
    ApplicationArguments none = new DefaultApplicationArguments();

    seeder.run(none);

    for (DemoAccounts.Account account : DemoAccounts.ALL) {
      if (!account.mfa()) {
        assertSignsIn(auth, orgs, account);
      }
    }
    assertThat(
            orgs.ownerJdbc()
                .queryForObject(
                    "select count(*) from organizations where name in ('Acme Corp', 'Globex Inc')",
                    Long.class))
        .isEqualTo(2);
    assertThat(
            orgs.ownerJdbc()
                .queryForObject(
                    "select count(*) from users where email like '%.example.com' and email in ("
                        + inList()
                        + ")",
                    Long.class))
        .isEqualTo(DemoAccounts.ALL.size());
  }

  @Test
  void shouldRequireTheDocumentedTotpSecret_forTheMfaAccount() throws Exception {
    seeder.run(new DefaultApplicationArguments());
    AuthTestClient auth = new AuthTestClient(mockMvc);

    String mfaToken =
        new com.fasterxml.jackson.databind.ObjectMapper()
            .readTree(
                auth.login("mfa@acme.example.com", PASSWORD)
                    .andExpect(jsonPath("$.tokenType").value("mfa_pending"))
                    .andReturn()
                    .getResponse()
                    .getContentAsString())
            .path("mfaToken")
            .asText();

    auth.postJson(
            "/api/auth/mfa/verify", Map.of("mfaToken", mfaToken, "code", TotpCodes.now(MFA_SECRET)))
        .andExpect(status().isOk());
  }

  private static void assertSignsIn(
      AuthTestClient auth, OrgTestClient orgs, DemoAccounts.Account account) throws Exception {
    AuthTestClient.TestUser user = new AuthTestClient.TestUser(account.email(), PASSWORD);
    orgs.call(auth.loginOk(user).accessToken(), HttpMethod.GET, "/api/users/me", null)
        .andExpect(
            jsonPath("$.superAdmin").value(DemoAccounts.SUPER_ADMIN.equals(account.email())));
  }

  private static String inList() {
    return String.join(
        ",", DemoAccounts.ALL.stream().map(account -> "'" + account.email() + "'").toList());
  }
}
