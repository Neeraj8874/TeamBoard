package com.teamboard.admin.api;

import com.teamboard.admin.application.ImpersonationSessionService;
import com.teamboard.admin.domain.NotImpersonatingException;
import com.teamboard.security.authentication.AuthenticatedUserToken;
import com.teamboard.security.authorization.RequireUser;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The impersonation the caller's own token belongs to. Called <em>with</em> the impersonation
 * token: describing it (for the banner) and ending it early. An ordinary token gets 404 {@code
 * not-impersonating}.
 */
@RestController
@RequestMapping("/api/impersonation/current")
public class ImpersonationController {

  private final ImpersonationSessionService sessions;
  private final AdminResponseMapper mapper;

  public ImpersonationController(ImpersonationSessionService sessions, AdminResponseMapper mapper) {
    this.sessions = sessions;
    this.mapper = mapper;
  }

  @GetMapping
  @RequireUser
  public CurrentImpersonationResponse describe(Authentication authentication) {
    AuthenticatedUserToken token = impersonation(authentication);
    return mapper.toResponse(
        sessions.describe(
            token.getPrincipal().userId(),
            token.impersonatorId().orElseThrow(NotImpersonatingException::new),
            token.token().getExpiresAt()));
  }

  /** Ends the impersonation; the token stops working immediately. */
  @DeleteMapping
  @RequireUser
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void end(Authentication authentication) {
    AuthenticatedUserToken token = impersonation(authentication);
    UUID impersonationId = token.getPrincipal().sessionId();
    sessions.end(impersonationId, token.getPrincipal().userId());
  }

  private static AuthenticatedUserToken impersonation(Authentication authentication) {
    if (authentication instanceof AuthenticatedUserToken token && token.isImpersonation()) {
      return token;
    }
    throw new NotImpersonatingException();
  }
}
