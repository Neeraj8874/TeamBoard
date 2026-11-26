package com.teamboard.auth.api;

import com.teamboard.auth.application.ReauthenticationCredentials;
import com.teamboard.auth.application.ReauthenticationService;
import com.teamboard.auth.application.SessionManagementService;
import com.teamboard.common.api.PageResponse;
import com.teamboard.common.web.ClientContext;
import com.teamboard.security.authentication.AuthenticatedUser;
import com.teamboard.security.authorization.NotWhileImpersonating;
import com.teamboard.security.authorization.RequireUser;
import jakarta.validation.Valid;
import java.util.Optional;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in user's sessions, including logout. Every operation is scoped to the caller: there
 * is no parameter naming a user.
 */
@RestController
@NotWhileImpersonating
@RequestMapping("/api/sessions")
public class SessionController {

  private final SessionManagementService sessions;
  private final SessionResponseMapper mapper;
  private final TokenResponses tokenResponses;
  private final ReauthenticationService reauthentication;

  public SessionController(
      SessionManagementService sessions,
      SessionResponseMapper mapper,
      TokenResponses tokenResponses,
      ReauthenticationService reauthentication) {
    this.sessions = sessions;
    this.mapper = mapper;
    this.tokenResponses = tokenResponses;
    this.reauthentication = reauthentication;
  }

  /** Active sessions, most recently used first. */
  @GetMapping
  @RequireUser
  public PageResponse<SessionResponse> listSessions(
      @AuthenticationPrincipal AuthenticatedUser user, @ParameterObject Pageable pageable) {
    return PageResponse.of(
        sessions.listSessions(user.userId(), user.sessionId(), pageable), mapper::toResponse);
  }

  /** Logout: ends the current session and deletes the refresh cookie. */
  @DeleteMapping("/current")
  @RequireUser
  public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthenticatedUser user) {
    sessions.logout(user.userId(), user.sessionId());
    return noContentClearingCookie();
  }

  /**
   * Sudo mode: confirms the password (and a TOTP or backup code if MFA is on) so this session may
   * perform sensitive actions ({@code @RequiresRecentAuth}) for the next few minutes.
   */
  @PostMapping("/current/reauthenticate")
  @RequireUser
  public ResponseEntity<Void> reauthenticate(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody ReauthenticateRequest request,
      ClientContext client) {
    reauthentication.reauthenticate(
        user.userId(),
        user.sessionId(),
        new ReauthenticationCredentials(
            Optional.ofNullable(request.password()), Optional.ofNullable(request.code())),
        client);
    return ResponseEntity.noContent().build();
  }

  /** Logout on all devices, including this one. */
  @DeleteMapping
  @RequireUser
  public ResponseEntity<Void> logoutEverywhere(@AuthenticationPrincipal AuthenticatedUser user) {
    sessions.logoutEverywhere(user.userId());
    return noContentClearingCookie();
  }

  /** Ends one of the caller's sessions; 404 if it is not one of theirs. */
  @DeleteMapping("/{sessionId}")
  @RequireUser
  public ResponseEntity<Void> revokeSession(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID sessionId) {
    sessions.revokeSession(user.userId(), sessionId);
    return ResponseEntity.noContent().build();
  }

  private ResponseEntity<Void> noContentClearingCookie() {
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, tokenResponses.clearedRefreshCookie())
        .build();
  }
}
