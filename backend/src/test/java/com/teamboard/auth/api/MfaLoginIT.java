package com.teamboard.auth.api;

import static com.teamboard.support.Problems.problemType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teamboard.support.AbstractIntegrationTest;
import com.teamboard.support.AuthTestClient;
import com.teamboard.support.MfaTestClient;
import com.teamboard.support.MfaTestClient.Enrolled;
import com.teamboard.support.OrgTestClient;
import com.teamboard.support.TotpCodes;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Two-step sign-in: the mfa_pending token, TOTP and backup codes, replay and lockout. */
class MfaLoginIT extends AbstractIntegrationTest {

  @Autowired private MockMvc mockMvc;
  private AuthTestClient auth;
  private MfaTestClient mfa;
  private Enrolled enrolled;

  @BeforeEach
  void setUp() throws Exception {
    auth = new AuthTestClient(mockMvc);
    mfa = new MfaTestClient(mockMvc, auth, new OrgTestClient(mockMvc).ownerJdbc());
    enrolled = mfa.enrolledUser();
  }

  @Test
  void shouldIssueOnlyAnMfaPendingToken_afterThePassword() throws Exception {
    auth.login(enrolled.user().email(), enrolled.user().password())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mfaToken").isNotEmpty())
        .andExpect(jsonPath("$.tokenType").value("mfa_pending"))
        .andExpect(jsonPath("$.expiresIn").value(300))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(cookie().doesNotExist(AuthTestClient.REFRESH_COOKIE));
  }

  @Test
  void shouldRejectTheMfaPendingToken_onTheApi() throws Exception {
    String mfaToken = mfa.mfaTokenFor(enrolled.user());

    mockMvc
        .perform(AuthTestClient.bearer(get("/api/users/me"), mfaToken))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldSignInWithAValidCode_andUseTheMfaTokenOnce() throws Exception {
    String mfaToken = mfa.mfaTokenFor(enrolled.user());

    mfa.verify(mfaToken, "000000")
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-mfa-code"));
    mfa.verify(mfaToken, TotpCodes.next(enrolled.secret()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(cookie().exists(AuthTestClient.REFRESH_COOKIE));
    mfa.verify(mfaToken, enrolled.backupCodes().get(0))
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-mfa-challenge"));
  }

  @Test
  void shouldRejectAReplayedTotpCode() throws Exception {
    String code = TotpCodes.next(enrolled.secret());
    mfa.verify(mfa.mfaTokenFor(enrolled.user()), code).andExpect(status().isOk());

    mfa.verify(mfa.mfaTokenFor(enrolled.user()), code)
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-mfa-code"));
  }

  @Test
  void shouldAcceptEachBackupCodeOnce_inAnyCaseAndSpacing() throws Exception {
    String backupCode = enrolled.backupCodes().get(3);
    String typed = backupCode.replace("-", " ").toLowerCase(Locale.ROOT);

    mfa.verify(mfa.mfaTokenFor(enrolled.user()), typed).andExpect(status().isOk());

    mfa.verify(mfa.mfaTokenFor(enrolled.user()), backupCode)
        .andExpect(status().isUnauthorized())
        .andExpect(problemType("invalid-mfa-code"));
  }

  @Test
  void shouldLockTheAccount_afterFiveWrongCodes() throws Exception {
    String mfaToken = mfa.mfaTokenFor(enrolled.user());
    for (int attempt = 0; attempt < 5; attempt++) {
      mfa.verify(mfaToken, "00000" + attempt).andExpect(status().isUnauthorized());
    }

    mfa.verify(mfaToken, TotpCodes.next(enrolled.secret())).andExpect(status().isUnauthorized());
    auth.login(enrolled.user().email(), enrolled.user().password())
        .andExpect(status().isUnauthorized());
  }

  @Test
  void shouldNotClearTheFailureCount_whenOnlyThePasswordSucceeds() throws Exception {
    String first = mfa.mfaTokenFor(enrolled.user());
    for (int attempt = 0; attempt < 3; attempt++) {
      mfa.verify(first, "11111" + attempt).andExpect(status().isUnauthorized());
    }
    String second = mfa.mfaTokenFor(enrolled.user());
    mfa.verify(second, "222220").andExpect(status().isUnauthorized());
    mfa.verify(second, "222221").andExpect(status().isUnauthorized());

    mfa.verify(second, enrolled.backupCodes().get(0)).andExpect(status().isUnauthorized());
  }
}
