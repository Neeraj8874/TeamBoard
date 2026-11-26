package com.teamboard.auth.api;

import com.teamboard.auth.application.oauth.OAuthAccountService;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireUser;
import com.teamboard.security.authorization.RequiresRecentAuth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's linked provider accounts. Not paginated: at most one link per configured provider.
 * New links are made only through sign-in and password confirmation ({@code /api/auth/oauth/link}).
 */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/users/me/oauth-accounts")
public class OAuthAccountController {

  private final OAuthAccountService accounts;

  public OAuthAccountController(OAuthAccountService accounts) {
    this.accounts = accounts;
  }

  @GetMapping
  @RequireUser
  public List<OAuthAccountResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
    return accounts.list(user.userId()).stream()
        .map(link -> new OAuthAccountResponse(link.provider(), link.email(), link.linkedAt()))
        .toList();
  }

  /** Unlinks; refused (409) if it is the account's last way to sign in. */
  @DeleteMapping("/{provider:[a-z][a-z0-9-]{1,31}}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  @RequireUser
  @RequiresRecentAuth
  public void unlink(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable String provider) {
    accounts.unlink(user.userId(), provider);
  }
}
